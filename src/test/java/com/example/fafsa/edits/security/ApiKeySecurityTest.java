package com.example.fafsa.edits.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.fafsa.edits.api.FixedClockConfig;
import java.nio.charset.StandardCharsets;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = {"fafsa.security.enabled=true", "fafsa.security.api-key=test-key-123"})
@Import(FixedClockConfig.class)
@AutoConfigureMockMvc
@AutoConfigureObservability
class ApiKeySecurityTest {

    private static final String BODY = readSample();

    @Autowired MockMvc mvc;

    private static String readSample() {
        try {
            return new ClassPathResource("samples/valid.json").getContentAsString(StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static MockHttpServletRequestBuilder validation() {
        return post("/api/v1/validations").contentType(MediaType.APPLICATION_JSON).content(BODY);
    }

    @Test
    void missingKeyIs401WithProblemJson() throws Exception {
        mvc.perform(validation()).andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "ApiKey"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void wrongKeyIs401AndIsNotEchoed() throws Exception {
        mvc.perform(validation().header("X-API-Key", "wrong-key-value")).andExpect(status().isUnauthorized())
                .andExpect(content().string(Matchers.not(Matchers.containsString("wrong-key-value"))));
    }

    @Test
    void keyOfDifferentLengthIs401() throws Exception {
        mvc.perform(validation().header("X-API-Key", "x")).andExpect(status().isUnauthorized());
        mvc.perform(validation().header("X-API-Key", "")).andExpect(status().isUnauthorized());
    }

    @Test
    void correctKeyIsAccepted() throws Exception {
        mvc.perform(validation().header("X-API-Key", "test-key-123")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALID"));
    }

    @Test
    void batchEndpointIsProtectedToo() throws Exception {
        var req = post("/api/v1/validations/batch").contentType(MediaType.APPLICATION_JSON)
                .content("{\"applications\":[" + BODY + "]}");
        mvc.perform(req).andExpect(status().isUnauthorized());
        mvc.perform(req.header("X-API-Key", "test-key-123")).andExpect(status().isOk());
    }

    @Test
    void healthStaysOpenForLoadBalancers() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void metricsRequireTheKey() throws Exception {
        mvc.perform(get("/actuator/prometheus")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/prometheus").header("X-API-Key", "test-key-123")).andExpect(status().isOk());
    }

    @Test
    void rejectedRequestsStillCarryARequestId() throws Exception {
        mvc.perform(validation()).andExpect(header().exists("X-Request-Id"));
    }

    @Test
    void healthSubPathsAreOpenButLookalikePathsAreNot() throws Exception {
        // /actuator/health/liveness is not exposed here (404), but it must not be answered with 401.
        mvc.perform(get("/actuator/health/liveness")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/healthz")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health-secret")).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownPathsAreDeniedWithoutAKeyRatherThanRevealedAs404() throws Exception {
        mvc.perform(get("/anything")).andExpect(status().isUnauthorized());
    }
}
