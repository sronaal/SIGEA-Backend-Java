package com.sigea.config;

import java.net.URI;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Req 5: only the configured frontend origin ({@code FRONTEND_URL}) is authorized cross-origin.
 * The {@link CorsConfigurationSource} bean is consumed by the Spring Security filter chain.
 *
 * <p>The origin is validated instead of being trusted: it must be a single absolute
 * {@code http}/{@code https} origin without wildcards. An absent, empty or malformed value fails
 * the startup, because a silent fallback would open the API to an unknown origin. The effective
 * origin is logged when the context starts.
 */
@Configuration
public class CorsConfig {

    private static final Logger log = LoggerFactory.getLogger(CorsConfig.class);

    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${FRONTEND_URL:}") String frontendUrl) {
        String origin = validateOrigin(frontendUrl);
        log.info("CORS allowed origin: {}", origin);
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of(origin));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    /**
     * Validates and normalizes the configured origin.
     *
     * @return the origin normalized as {@code scheme://host[:port]}
     * @throws IllegalStateException when the value is absent, empty, not a URL, not an
     *         {@code http}/{@code https} URL, without host or with a wildcard
     */
    static String validateOrigin(String configuredValue) {
        if (configuredValue == null || configuredValue.isBlank()) {
            throw new IllegalStateException(
                    "FRONTEND_URL must be configured with the single allowed origin (scheme://host[:port])");
        }
        String candidate = configuredValue.trim();
        if (candidate.contains("*")) {
            throw new IllegalStateException("FRONTEND_URL must not contain wildcards: " + candidate);
        }
        URI uri;
        try {
            uri = URI.create(candidate);
        } catch (IllegalArgumentException invalidUrl) {
            throw new IllegalStateException("FRONTEND_URL is not a valid URL: " + candidate, invalidUrl);
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            throw new IllegalStateException("FRONTEND_URL must use the http or https scheme: " + candidate);
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalStateException("FRONTEND_URL must contain a host: " + candidate);
        }
        String path = uri.getPath();
        if (path != null && !path.isBlank() && !path.equals("/")) {
            throw new IllegalStateException("FRONTEND_URL must not contain a path: " + candidate);
        }
        StringBuilder origin = new StringBuilder(scheme.toLowerCase()).append("://").append(host.toLowerCase());
        if (uri.getPort() != -1) {
            origin.append(':').append(uri.getPort());
        }
        return origin.toString();
    }

}
