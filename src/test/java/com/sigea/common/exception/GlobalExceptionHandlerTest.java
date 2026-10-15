package com.sigea.common.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@WebMvcTest(controllers = FixtureController.class)
@AutoConfigureMockMvc(addFilters = false)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void validationFailureReturnsContractFields() throws Exception {
        mockMvc.perform(post("/_fixture/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message", containsString("name")))
                .andExpect(jsonPath("$.path").value("/_fixture/validation"));
    }

    @Test
    void missingRequiredFieldIsAlsoRejectedWithContract() throws Exception {
        mockMvc.perform(post("/_fixture/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message", containsString("name")));
    }

    @Test
    void unhandledExceptionReturns500WithoutLeakingInternals() throws Exception {
        MvcResult result = mockMvc.perform(get("/_fixture/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.path").value("/_fixture/boom"))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body)
                .doesNotContain("internal detail")
                .doesNotContain("IllegalStateException")
                .doesNotContain("secret")
                .doesNotContain("abc123")
                .doesNotContain("java.lang")
                .doesNotContain("\tat ");
    }

    @Test
    void malformedJsonBodyReturnsBadRequestNotServerError() throws Exception {
        mockMvc.perform(post("/_fixture/validation").contentType(MediaType.APPLICATION_JSON).content("{\"name\": "))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(400)).andExpect(jsonPath("$.error").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.path").value("/_fixture/validation"));
    }

    @Test
    void unsupportedHttpMethodReturnsMethodNotAllowedNotServerError() throws Exception {
        mockMvc.perform(post("/_fixture/boom"))
                .andExpect(status().isMethodNotAllowed()).andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.error").value("METHOD_NOT_ALLOWED")).andExpect(jsonPath("$.path").value("/_fixture/boom"));
    }

    @Test
    void methodNotAllowedResponseKeepsFrameworkAllowHeader() throws Exception {
        mockMvc.perform(post("/_fixture/boom"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string(HttpHeaders.ALLOW, containsString("GET")));
    }

    @Test
    void unknownRouteReturnsNotFoundContract() throws Exception {
        mockMvc.perform(get("/_fixture/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/_fixture/does-not-exist"));
    }

}
