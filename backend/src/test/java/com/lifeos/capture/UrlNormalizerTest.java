package com.lifeos.capture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lifeos.shared.web.ApiException;
import org.junit.jupiter.api.Test;

class UrlNormalizerTest {

    @Test
    void normalizesHostPortAndTrailingSlash() {
        UrlNormalizer.NormalizedUrl result =
                UrlNormalizer.validateAndNormalize("  HTTPS://Example.COM:443/docs/intro/?ref=1  ");

        assertThat(result).isNotNull();
        assertThat(result.normalized()).isEqualTo("https://example.com/docs/intro?ref=1");
    }

    @Test
    void rejectsNonHttpSchemesToPreventXss() {
        assertThatThrownBy(() -> UrlNormalizer.validateAndNormalize("javascript:alert(1)"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("http:// and https://");
    }
}
