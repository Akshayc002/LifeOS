package com.lifeos.integrations;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TokenEncryptionServiceTest {

    @Test
    void encryptsWithRandomIvAndDecryptsCleanly() {
        IntegrationProperties props = new IntegrationProperties();
        props.setEncryptionKey("test-strong-secret-key-for-lifeos-aes-gcm");
        TokenEncryptionService svc = new TokenEncryptionService(props);

        String secret = "ghp_ExampleSecretToken123456";
        String enc1 = svc.encrypt(secret);
        String enc2 = svc.encrypt(secret);

        assertThat(enc1).isNotEqualTo(secret);
        assertThat(enc1).isNotEqualTo(enc2);
        assertThat(svc.decrypt(enc1)).isEqualTo(secret);
        assertThat(svc.decrypt(enc2)).isEqualTo(secret);
    }
}
