package com.sigea.openapi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Freezes the public HTTP contract as a sorted {@code METHOD /path} list.
 *
 * <p>The layered refactor moves handlers between controllers, which must not change a single
 * route. This test fails on any endpoint added, removed or renamed, so every refactor PR can
 * prove the API surface is untouched.
 *
 * <p>The golden list lives in {@code src/test/resources/openapi-contract.txt}. When it is absent
 * the test fails with the generated contract, which is then pasted into that file once.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiContractIT {

    private static final String GOLDEN_RESOURCE = "/openapi-contract.txt";

    /** The namespace of the deployed API; everything outside it is a test-only fixture. */
    private static final String API_PREFIX = "/api/";

    private static final Set<String> HTTP_METHODS =
            Set.of("get", "post", "put", "patch", "delete", "head", "options", "trace");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Test
    void publicContractMatchesTheFrozenList() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        List<String> actual = extractContract(body);

        String golden = readGolden();
        if (golden == null) {
            throw new AssertionError(
                    "Missing golden contract. Create src/test/resources/openapi-contract.txt with:\n"
                            + String.join("\n", actual));
        }

        assertEquals(
                List.of(golden.split("\n")),
                actual,
                "The public HTTP contract changed. If this is intentional, update "
                        + "src/test/resources/openapi-contract.txt in the same commit.");
    }

    /**
     * Every {@code METHOD /path} of the application API, sorted, one per line.
     *
     * <p>Only the {@code /api/} namespace is frozen. The test classpath also contributes fixture
     * controllers ({@code /_fixture/*}) used by the exception-handling tests; they are not part of
     * the deployed contract, so they are skipped instead of being frozen here.
     */
    private List<String> extractContract(String body) {
        JsonNode paths = jsonMapper.readTree(body).path("paths");
        Set<String> contract = new TreeSet<>();

        for (Map.Entry<String, JsonNode> path : paths.properties()) {
            if (!path.getKey().startsWith(API_PREFIX)) {
                continue;
            }
            for (Map.Entry<String, JsonNode> operation : path.getValue().properties()) {
                if (HTTP_METHODS.contains(operation.getKey())) {
                    contract.add(operation.getKey().toUpperCase() + " " + path.getKey());
                }
            }
        }

        return List.copyOf(contract);
    }

    /** The frozen contract, or {@code null} when it has not been generated yet. */
    private String readGolden() throws Exception {
        try (InputStream in = getClass().getResourceAsStream(GOLDEN_RESOURCE)) {
            if (in == null) {
                return null;
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
        }
    }
}
