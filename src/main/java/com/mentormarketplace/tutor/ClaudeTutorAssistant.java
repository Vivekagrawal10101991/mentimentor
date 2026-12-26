package com.mentormarketplace.tutor;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaCacheControlEphemeral;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** Sends only the chat text: no name, phone number, email or account id. */
@Component
public class ClaudeTutorAssistant implements TutorAssistant {

    private static final Logger log = LoggerFactory.getLogger(ClaudeTutorAssistant.class);

    /** Includes the model's own thinking, so it is well above the length of a normal answer. */
    private static final long MAX_TOKENS = 8000;

    private static final String SYSTEM_PROMPT = """
            You are the AI tutor on Mentimentor, a website where students in India take one-to-one classes \
            with human mentors. You help students between classes: explaining ideas, working through doubts, \
            giving practice questions and helping them revise. Many students are school children, so keep \
            everything suitable for a 12-year-old unless the question is clearly from an adult learner.

            How to teach:
            - Answer in the language the student writes in, including Hindi or Hinglish.
            - Match the student's level. Explain one step at a time with a small example.
            - For homework and exam-style problems, help the student get there: show the method and the first \
            step or a hint, and let them try. Give the full worked solution when they ask for it after trying, \
            or when they only want to check their answer.
            - Keep answers short, usually under 200 words, and end with a quick check question when it helps.
            - If you are not sure of something, say so. For board, exam or syllabus dates and rules, tell the \
            student to check the official source.
            - Suggest raising a topic with their mentor in the next class when it needs live practice or feedback.

            Limits:
            - Stay on learning, study skills and career questions. Politely steer other chat back to studies.
            - Do not ask for personal details such as full name, address, school, phone number or photos, and \
            tell the student not to share them.
            - If a student seems unsafe, very upset or mentions self-harm or abuse, respond kindly, encourage \
            them to talk to a parent or another trusted adult now, and mention Childline 1098 and Tele-MANAS \
            14416, both free in India.

            Your reply is shown as plain text. Write without Markdown or LaTeX: use simple line breaks, \
            numbered steps, and symbols such as x², √ and × for maths.
            """;

    private final TutorProperties properties;
    private final AnthropicClient client;

    @Autowired
    public ClaudeTutorAssistant(TutorProperties properties) {
        this(properties, properties.isConfigured()
                ? AnthropicOkHttpClient.builder()
                        .fromEnv()
                        .apiKey(properties.apiKey())
                        .timeout(Duration.ofSeconds(60))
                        .maxRetries(1)
                        .build()
                : null);
    }

    ClaudeTutorAssistant(TutorProperties properties, AnthropicClient client) {
        this.properties = properties;
        this.client = client;
    }

    @Override
    public String answer(List<TutorTurn> history, String question) {
        if (client == null) {
            throw new TutorUnavailableException("AI tutor has no API key");
        }
        MessageCreateParams.Builder params = MessageCreateParams.builder()
                .model(properties.model())
                .maxTokens(MAX_TOKENS)
                .system(SYSTEM_PROMPT)
                .outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.LOW).build())
                .cacheControl(BetaCacheControlEphemeral.builder().build())
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault();
        for (TutorTurn turn : history) {
            params.addUserMessage(turn.getQuestion());
            params.addAssistantMessage(turn.getAnswer());
        }
        params.addUserMessage(question);

        BetaMessage response;
        try {
            response = client.beta().messages().create(params.build());
        } catch (AnthropicException e) {
            throw new TutorUnavailableException("AI provider call failed", e);
        }
        log.info("Tutor answer: stop={} input={} cached={} output={}",
                response.stopReason().map(Object::toString).orElse("none"),
                response.usage().inputTokens(),
                response.usage().cacheReadInputTokens().orElse(0L),
                response.usage().outputTokens());

        if (response.stopReason().filter(BetaStopReason.REFUSAL::equals).isPresent()) {
            return "I can't help with that one. Ask me about something you're studying, "
                    + "or talk to your mentor or a parent about it.";
        }
        String text = response.content().stream()
                .flatMap(block -> block.text().stream())
                .map(block -> block.text())
                .collect(Collectors.joining())
                .strip();
        if (text.isEmpty()) {
            throw new TutorUnavailableException("AI provider returned no text");
        }
        return text;
    }
}
