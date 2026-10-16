package com.sigea.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Req 6: default-deny. Only the allow-list (health, OpenAPI, Swagger UI) is public; every other
 * route, including the test-only {@code /_fixture} controller, requires authentication and fails
 * with the central {@code ApiError} contract.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityIT {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void permitListedRouteIsNotBlockedBySecurity() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }

    @Test
    void protectedRouteRequiresAuthenticationWithErrorContract() throws Exception {
        mockMvc.perform(get("/_fixture/boom"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("AUTHENTICATION_REQUIRED"))
                .andExpect(jsonPath("$.path").value("/_fixture/boom"));
    }

    @Test
    void unknownRouteIsDeniedByDefault() throws Exception {
        mockMvc.perform(get("/api/does-not-exist"))
                .andExpect(status().isUnauthorized());
    }

}
