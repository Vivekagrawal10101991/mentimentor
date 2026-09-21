package com.mentormarketplace.calendar.crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.mentormarketplace.config.GoogleOAuthProperties;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class TokenEncryptionServiceTest {

    @Test
    void encryptDecryptRoundTrip() {
        byte[] key = new byte[32];
        for (int i = 0; i < 32; i++) {
            key[i] = (byte) i;
        }
        String encodedKey = Base64.getEncoder().encodeToString(key);
        TokenEncryptionService service = new TokenEncryptionService(
                new GoogleOAuthProperties("cid", "secret", "http://localhost/cb", encodedKey, "http://localhost:5173")
        );

        String cipher1 = service.encrypt("refresh-token-value");
        String cipher2 = service.encrypt("refresh-token-value");
        assertNotEquals(cipher1, cipher2);
        assertEquals("refresh-token-value", service.decrypt(cipher1));
        assertEquals("refresh-token-value", service.decrypt(cipher2));
    }

    @Test
    void rejectsBlankPlaintext() {
        byte[] key = new byte[32];
        String encodedKey = Base64.getEncoder().encodeToString(key);
        TokenEncryptionService service = new TokenEncryptionService(
                new GoogleOAuthProperties("cid", "secret", "http://localhost/cb", encodedKey, "http://localhost:5173")
        );
        assertThrows(IllegalArgumentException.class, () -> service.encrypt(""));
    }
}
