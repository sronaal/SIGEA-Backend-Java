package com.sigea.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class CorsConfigTest {

    @Test
    void aValidOriginIsNormalized() {
        assertThat(CorsConfig.validateOrigin("http://localhost:5173")).isEqualTo("http://localhost:5173");
        assertThat(CorsConfig.validateOrigin("https://app.sigea.edu.co")).isEqualTo("https://app.sigea.edu.co");
        assertThat(CorsConfig.validateOrigin("https://app.sigea.edu.co/")).isEqualTo("https://app.sigea.edu.co");
        assertThat(CorsConfig.validateOrigin("  https://app.sigea.edu.co  ")).isEqualTo("https://app.sigea.edu.co");
    }

    @Test
    void anAbsentOriginFailsTheStartup() {
        assertThatThrownBy(() -> CorsConfig.validateOrigin(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FRONTEND_URL");
    }

    @Test
    void anEmptyOriginFailsTheStartup() {
        assertThatThrownBy(() -> CorsConfig.validateOrigin("   "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FRONTEND_URL");
    }

    @Test
    void aWildcardOriginIsRejected() {
        assertThatThrownBy(() -> CorsConfig.validateOrigin("https://*.sigea.edu.co"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("wildcard");
    }

    @Test
    void anOriginWithoutSchemeIsRejected() {
        assertThatThrownBy(() -> CorsConfig.validateOrigin("localhost:5173"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void anOriginWithAnUnsupportedSchemeIsRejected() {
        assertThatThrownBy(() -> CorsConfig.validateOrigin("ftp://localhost"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("scheme");
    }

    @Test
    void anOriginWithoutHostIsRejected() {
        assertThatThrownBy(() -> CorsConfig.validateOrigin("http://"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void anOriginWithAPathIsRejected() {
        assertThatThrownBy(() -> CorsConfig.validateOrigin("http://localhost:5173/app"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("path");
    }

}
