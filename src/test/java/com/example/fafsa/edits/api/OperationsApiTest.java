package com.example.fafsa.edits.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@Import(FixedClockConfig.class)
@AutoConfigureMockMvc
@AutoConfigureObservability
class OperationsApiTest {

    @Autowired MockMvc mvc;

    private void postInvalidSample(String requestId) throws Exception {
        String body = new ClassPathResource("samples/invalid.json").getContentAsString(StandardCharsets.UTF_8);
        var req = post("/api/v1/validations").contentType(MediaType.APPLICATION_JSON).content(body);
        if (requestId != null) {
            req = req.header("X-Request-Id", requestId);
        }
        mvc.perform(req).andExpect(status().isOk());
    }

    @Test
    void healthEndpointIsUp() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void prometheusEndpointExposesValidationMetrics() throws Exception {
        postInvalidSample(null);
        mvc.perform(get("/actuator/prometheus")).andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("fafsa_validations_total{status=\"INVALID\"")))
                .andExpect(content().string(Matchers.containsString("fafsa_rule_failures_total{rule=\"EDIT-001\"")))
                .andExpect(content().string(Matchers.containsString("fafsa_validation_duration_seconds_count")));
    }

    @Test
    void sensitiveActuatorEndpointsAreNotExposed() throws Exception {
        mvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/beans")).andExpect(status().isNotFound());
    }

    @Test
    void responseCarriesAGeneratedRequestId() throws Exception {
        String body = new ClassPathResource("samples/valid.json").getContentAsString(StandardCharsets.UTF_8);
        mvc.perform(post("/api/v1/validations").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(header().string("X-Request-Id", Matchers.matchesPattern("[0-9a-f-]{36}")));
    }

    @Test
    void safeClientRequestIdIsEchoed() throws Exception {
        mvc.perform(get("/actuator/health").header("X-Request-Id", "abc-123_DEF.4"))
                .andExpect(header().string("X-Request-Id", "abc-123_DEF.4"));
    }

    @Test
    void unsafeClientRequestIdIsReplaced() throws Exception {
        mvc.perform(get("/actuator/health").header("X-Request-Id", "bad id\twith spaces"))
                .andExpect(header().string("X-Request-Id", Matchers.matchesPattern("[0-9a-f-]{36}")));
        mvc.perform(get("/actuator/health").header("X-Request-Id", "x".repeat(65)))
                .andExpect(header().string("X-Request-Id", Matchers.matchesPattern("[0-9a-f-]{36}")));
    }
}
