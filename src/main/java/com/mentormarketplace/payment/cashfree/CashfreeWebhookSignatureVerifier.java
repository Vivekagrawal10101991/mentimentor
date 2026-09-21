package com.mentormarketplace.payment.cashfree;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * Verifies Cashfree webhook signatures per current docs:
 * expected = Base64(HMAC-SHA256(secret, timestamp + rawBody))
 */
@Component
public class CashfreeWebhookSignatureVerifier {

    private final CashfreeProperties properties;

    public CashfreeWebhookSignatureVerifier(CashfreeProperties properties) {
        this.properties = properties;
    }

    public boolean verify(String signature, String timestamp, String rawBody) {
        if (signature == null || signature.isBlank() || timestamp == null || timestamp.isBlank() || rawBody == null) {
            return false;
        }
        String secret = properties.signatureSecret();
        if (secret == null || secret.isBlank()) {
            return false;
        }
        try {
            String payload = timestamp + rawBody;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            String computed = Base64.getEncoder().encodeToString(digest);
            return MessageDigest.isEqual(
                    computed.getBytes(StandardCharsets.UTF_8),
                    signature.getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception ex) {
            return false;
        }
    }
}
