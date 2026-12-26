package com.mentormarketplace.tutor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Talks to a stand-in for the AI provider on this machine. */
class ClaudeTutorAssistantTest {

    private HttpServer server;
    private ClaudeTutorAssistant assistant;
    private volatile int status = 200;
    private volatile String reply;
    private volatile JsonNode sent;

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/v1/messages", exchange -> {
            sent = new ObjectMapper().readTree(exchange.getRequestBody());
            byte[] body = reply.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        assistant = new ClaudeTutorAssistant(
                new TutorProperties("test-key", "test-model", 20, 30),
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
    void sendsTheChatAndReturnsTheText() {
        reply = message("end_turn", """
                {"type":"thinking","thinking":"","signature":"s"},{"type":"text","text":"Try x = 2 first."}""");

        String answer = assistant.answer(List.of(new TutorTurn(null, "Hi", "Hello!")), "Solve x² = 4");

        assertEquals("Try x = 2 first.", answer);
        assertEquals("test-model", sent.path("model").asText());
        assertEquals("medium", sent.path("output_config").path("effort").asText());
        assertFalse(sent.has("fallbacks"), "the low-cost model does not support fallbacks");
        assertFalse(sent.path("system").asText().contains("\\"));
        assertEquals(3, sent.path("messages").size());
        assertEquals("assistant", sent.path("messages").get(1).path("role").asText());
        assertEquals("Solve x² = 4", sent.path("messages").get(2).path("content").asText());
    }

    @Test
    void refusalBecomesAGentleReply() {
        reply = message("refusal", "");
        assertTrue(assistant.answer(List.of(), "...").startsWith("I can't help with that one."));
    }

    @Test
    void providerErrorIsReportedAsUnavailable() {
        status = 401;
        reply = """
                {"type":"error","error":{"type":"authentication_error","message":"invalid key"}}""";
        assertThrows(TutorUnavailableException.class, () -> assistant.answer(List.of(), "Why?"));
    }

    private static String message(String stopReason, String content) {
        return """
                {"id":"msg_1","type":"message","role":"assistant","model":"test-model","content":[%s],
                 "stop_reason":"%s","stop_sequence":null,"usage":{"input_tokens":10,"output_tokens":5}}"""
                .formatted(content, stopReason);
    }
}
