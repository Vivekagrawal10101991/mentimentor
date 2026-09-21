package com.mentormarketplace.payment.cashfree;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

class CashfreeWebhookSignatureVerifierTest {

    @Test
    void acceptsValidSignature() throws Exception {
        CashfreeProperties props = new CashfreeProperties(
                "sandbox", "app", "secret-key", "2026-01-01", "", "http://localhost/callback", true
        );
        CashfreeWebhookSignatureVerifier verifier = new CashfreeWebhookSignatureVerifier(props);
        String timestamp = "1686217237543";
        String rawBody = "{\"type\":\"PAYMENT_SUCCESS_WEBHOOK\",\"data\":{}}";
        String signature = hmac(props.secretKey(), timestamp + rawBody);
        assertTrue(verifier.verify(signature, timestamp, rawBody));
    }

    @Test
    void rejectsTamperedBody() throws Exception {
        CashfreeProperties props = new CashfreeProperties(
                "sandbox", "app", "secret-key", "2026-01-01", "", "http://localhost/callback", true
        );
        CashfreeWebhookSignatureVerifier verifier = new CashfreeWebhookSignatureVerifier(props);
        String timestamp = "1686217237543";
        String rawBody = "{\"type\":\"PAYMENT_SUCCESS_WEBHOOK\"}";
        String signature = hmac(props.secretKey(), timestamp + rawBody);
        assertFalse(verifier.verify(signature, timestamp, rawBody + "x"));
    }

    @Test
    void rejectsMissingHeaders() {
        CashfreeProperties props = new CashfreeProperties(
                "sandbox", "app", "secret-key", "2026-01-01", "", "http://localhost/callback", true
        );
        CashfreeWebhookSignatureVerifier verifier = new CashfreeWebhookSignatureVerifier(props);
        assertFalse(verifier.verify(null, "1", "{}"));
        assertFalse(verifier.verify("sig", null, "{}"));
    }

    private static String hmac(String secret, String payload) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return Base64.getEncoder().encodeToString(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }
}
