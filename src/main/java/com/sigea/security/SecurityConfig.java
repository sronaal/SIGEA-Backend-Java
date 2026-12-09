package com.sigea.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import com.sigea.auth.service.JwtTokenService;

/**
 * Req 6: default-deny REST security. The allow-list keeps the actuator health probe and the
 * OpenAPI/Swagger documentation public (the custom chain replaces Boot's management default,
 * which is why health must be permitted explicitly); everything else requires authentication.
 *
 * <p>Guardian access adds exactly two public routes (the OTP request and its verification) and
 * one scope-protected route (the academic profile). The application access adds the public login
 * and segregates the routes by scope: the student routes require {@code SCOPE_STUDENT} and the
 * teacher routes require {@code SCOPE_TEACHER}. The bearer tokens are validated by the resource
 * server, and both the 401 and the 403 keep rendering the central {@code ApiError} contract.
 */
@Configuration
public class SecurityConfig {

    private static final String[] PUBLIC_PATHS = {
            "/actuator/health",
            "/actuator/health/**",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
    };

    private static final String GUARDIAN_REQUEST = "/api/v1/guardian-access/request";
    private static final String GUARDIAN_VERIFY = "/api/v1/guardian-access/verify";
    private static final String GUARDIAN_PROFILE = "/api/v1/guardian-access/profile";

    private static final String LOGIN = "/api/v1/auth/login";
    private static final String REFRESH = "/api/v1/auth/refresh";
    private static final String LOGOUT = "/api/v1/auth/logout";
    private static final String SESSION_IDENTITY = "/api/v1/auth/me";
    private static final String FILE_CONTENT = "/api/v1/files/**";

    private static final String STUDENT_SCOPE = "SCOPE_" + JwtTokenService.STUDENT_SCOPE;
    private static final String TEACHER_SCOPE = "SCOPE_" + JwtTokenService.TEACHER_SCOPE;

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            RestAuthenticationEntryPoint authenticationEntryPoint,
            RestAccessDeniedHandler accessDeniedHandler) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .requestMatchers(HttpMethod.POST, GUARDIAN_REQUEST, GUARDIAN_VERIFY).permitAll()
                        // The login, the refresh and the logout are public: the last two carry
                        // the refresh token that authenticates them, so no bearer token is needed.
                        .requestMatchers(HttpMethod.POST, LOGIN, REFRESH, LOGOUT).permitAll()
                        .requestMatchers(HttpMethod.GET, SESSION_IDENTITY).hasAnyAuthority(STUDENT_SCOPE,
                                TEACHER_SCOPE)
                        // Delivery attachments: both roles may reach the endpoint and the access
                        // resolver decides over their own deliveries or assignments.
                        .requestMatchers(FILE_CONTENT).hasAnyAuthority(STUDENT_SCOPE, TEACHER_SCOPE)
                        .requestMatchers("/api/v1/students/**").hasAuthority(STUDENT_SCOPE)
                        // The delivery of an activity belongs to the student and must be declared
                        // BEFORE the teacher wildcard: the first matching matcher wins.
                        .requestMatchers(HttpMethod.POST, "/api/v1/activities/{id}/submissions")
                        .hasAuthority(STUDENT_SCOPE)
                        .requestMatchers("/api/v1/teachers/**", "/api/v1/assignments/**",
                                "/api/v1/assessments/**", "/api/v1/submissions/**",
                                "/api/v1/activities/**")
                        .hasAuthority(TEACHER_SCOPE)
                        .requestMatchers(HttpMethod.GET, GUARDIAN_PROFILE)
                        .hasAuthority("SCOPE_" + JwtTokenService.GUARDIAN_SCOPE)
                        .anyRequest().authenticated())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler));
        return http.build();
    }

    /**
     * Maps the {@code scope} claim to {@code SCOPE_} authorities, so the guardian scope becomes
     * {@code SCOPE_GUARDIAN_READONLY}.
     */
    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authoritiesConverter = new JwtGrantedAuthoritiesConverter();
        authoritiesConverter.setAuthoritiesClaimName("scope");
        authoritiesConverter.setAuthorityPrefix("SCOPE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);
        return converter;
    }

}
