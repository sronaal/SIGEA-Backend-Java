package com.sigea.security;

import java.io.IOException;
import java.time.Instant;

import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import com.sigea.common.response.ApiError;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

/** Req 6: unauthenticated requests get 401 rendered as the central {@link ApiError} contract. */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    public static final String AUTHENTICATION_REQUIRED = "AUTHENTICATION_REQUIRED";

    private final JsonMapper jsonMapper;

    public RestAuthenticationEntryPoint(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException {
        ApiError error = new ApiError(Instant.now(), HttpServletResponse.SC_UNAUTHORIZED, AUTHENTICATION_REQUIRED,
                "Authentication is required to access this resource.", request.getRequestURI());
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        jsonMapper.writeValue(response.getOutputStream(), error);
    }
}
