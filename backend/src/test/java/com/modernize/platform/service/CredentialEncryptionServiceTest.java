package com.modernize.platform.service;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CredentialEncryptionServiceTest {

    private CredentialEncryptionService withKey(String base64Key) {
        CredentialEncryptionService service = new CredentialEncryptionService();
        ReflectionTestUtils.setField(service, "base64Key", base64Key);
        return service;
    }

    @Test
    void encryptThenDecrypt_roundTripsToOriginalPlaintext() {
        String key = Base64.getEncoder().encodeToString(new byte[32]);
        CredentialEncryptionService service = withKey(key);

        String ciphertext = service.encrypt("ghp_test_token_value");

        assertThat(ciphertext).isNotEqualTo("ghp_test_token_value");
        assertThat(service.decrypt(ciphertext)).isEqualTo("ghp_test_token_value");
    }

    @Test
    void encrypt_withNoKeyConfigured_failsClosedInsteadOfStoringPlaintext() {
        CredentialEncryptionService service = withKey("");

        assertThatThrownBy(() -> service.encrypt("secret"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void decrypt_withNoKeyConfigured_failsClosedInsteadOfReturningGarbage() {
        CredentialEncryptionService service = withKey("");

        assertThatThrownBy(() -> service.decrypt("anything"))
                .isInstanceOf(IllegalStateException.class);
    }
}
