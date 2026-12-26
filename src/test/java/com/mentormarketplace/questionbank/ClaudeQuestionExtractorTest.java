package com.mentormarketplace.questionbank;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mentormarketplace.questionbank.QuestionExtractor.ExtractorUnavailableException;
import com.mentormarketplace.questionbank.QuestionExtractor.PageBatch;
import com.mentormarketplace.questionbank.QuestionExtractor.UnreadablePagesException;
import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Talks to a stand-in for the AI provider on this machine. */
class ClaudeQuestionExtractorTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final PageBatch BATCH = new PageBatch(new byte[] {1, 2, 3}, 5, 4, true, "Physics", "", "Light",
            List.of("Physics > Class 10 > Light > Mirrors > "));

    private HttpServer server;
    private ClaudeQuestionExtractor extractor;
    private volatile int status = 200;
    private volatile String reply;
    private volatile JsonNode sent;

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/v1/messages", exchange -> {
            sent = JSON.readTree(exchange.getRequestBody());
            byte[] body = reply.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        extractor = new ClaudeQuestionExtractor(new QuestionBankProperties("test-key", "test-model"),
                AnthropicOkHttpClient.builder()
                        .baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
                        .apiKey("test-key")
                        .maxRetries(0)
                        .build());
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void sendsThePagesAndReturnsTheQuestions() throws Exception {
        reply = message("end_turn", """
                {"questions":[{"page":2,"subject":"Physics","grade":"Class 10","chapter":"Light","topic":"Mirrors",
                "subtopic":"","difficulty":"EASY","type":"MULTIPLE_CHOICE","text":"Which mirror converges light?",
                "options":["Convex","Concave"],"correctOptions":[2],"answer":"","explanation":"It curves inward.",
                "answerPrinted":true,"needsFigure":false}]}""");

        var questions = extractor.extract(BATCH);

        assertEquals(1, questions.size());
        assertEquals(Difficulty.EASY, questions.getFirst().difficulty());
        assertEquals(List.of(2), questions.getFirst().correctOptions());
        assertEquals("test-model", sent.path("model").asText());
        assertEquals("medium", sent.path("output_config").path("effort").asText());
        assertEquals("json_schema", sent.path("output_config").path("format").path("type").asText());
        assertFalse(sent.has("fallbacks"), "the low-cost model does not support fallbacks");
        assertFalse(sent.path("system").asText().contains("\\"));
        JsonNode content = sent.path("messages").get(0).path("content");
        assertEquals("document", content.get(0).path("type").asText());
        assertEquals("AQID", content.get(0).path("source").path("data").asText());
        String instructions = content.get(1).path("text").asText();
        assertTrue(instructions.contains("first 4 page(s)"));
        assertTrue(instructions.contains("Physics > Class 10 > Light > Mirrors"));
    }

    @Test
    void cutOffRefusedOrBrokenAnswersAreUnreadablePages() throws Exception {
        for (String[] answer : new String[][] {
                {"max_tokens", "{\"questions\":[{\"pa"}, {"refusal", ""}, {"end_turn", "not json"}}) {
            reply = message(answer[0], answer[1]);
            assertThrows(UnreadablePagesException.class, () -> extractor.extract(BATCH), answer[0]);
        }
    }

    @Test
    void tellsTemporaryProblemsFromLastingOnes() {
        reply = "{\"type\":\"error\",\"error\":{\"type\":\"x\",\"message\":\"x\"}}";
        for (int code : new int[] {429, 500, 529}) {
            status = code;
            assertTrue(problem().isTemporary(), "status " + code);
        }
        for (int code : new int[] {400, 401, 403, 404}) {
            status = code;
            assertFalse(problem().isTemporary(), "status " + code);
        }
        status = 413;
        assertThrows(UnreadablePagesException.class, () -> extractor.extract(BATCH));
    }

    @Test
    void isOffWithoutAKey() {
        assertFalse(new ClaudeQuestionExtractor(new QuestionBankProperties(" ", "test-model")).isReady());
    }

    private ExtractorUnavailableException problem() {
        return assertThrows(ExtractorUnavailableException.class, () -> extractor.extract(BATCH));
    }

    private static String message(String stopReason, String text) throws Exception {
        return """
                {"id":"msg_1","type":"message","role":"assistant","model":"test-model","content":[%s],
                "stop_reason":"%s","stop_sequence":null,"usage":{"input_tokens":10,"output_tokens":5}}"""
                .formatted(text.isEmpty() ? "" : "{\"type\":\"text\",\"text\":" + JSON.writeValueAsString(text) + "}",
                        stopReason);
    }
}
