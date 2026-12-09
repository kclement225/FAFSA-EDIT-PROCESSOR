package com.example.fafsa.edits.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@Import(FixedClockConfig.class)
@AutoConfigureMockMvc
class ValidationApiTest {

    @Autowired MockMvc mvc;

    private ResultActions submit(String body) throws Exception {
        return mvc.perform(post("/api/v1/validations").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String sample(String name) throws IOException {
        return new ClassPathResource("samples/" + name).getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void validSampleIsValid() throws Exception {
        submit(sample("valid.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALID"))
                .andExpect(jsonPath("$.results.length()").value(7))
                .andExpect(jsonPath("$.summary.failedErrors").value(0))
                .andExpect(jsonPath("$.summary.skipped").value(1));
    }

    @Test
    void invalidSampleFailsAllSevenRulesAndReturns200() throws Exception {
        submit(sample("invalid.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INVALID"))
                .andExpect(jsonPath("$.summary.failedErrors").value(7))
                .andExpect(jsonPath("$.results[0].ruleId").value("EDIT-001"))
                .andExpect(jsonPath("$.results[0].status").value("FAILED"))
                .andExpect(jsonPath("$.results[0].violations[0].suggestion").isNotEmpty());
    }

    @Test
    void emptyObjectReportsFailuresInsteadOfCrashing() throws Exception {
        submit("{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INVALID"));
    }

    @Test
    void enumsAreCaseInsensitive() throws Exception {
        submit(sample("valid.json").replace("\"dependent\"", "\"DEPENDENT\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALID"));
    }

    @Test
    void malformedJsonIs400() throws Exception {
        submit("{not json").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Malformed request"));
    }

    @Test
    void badDateFormatIs400AndDoesNotEchoInput() throws Exception {
        submit(sample("valid.json").replace("2003-05-15", "05/15/2003"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("05/15/2003"))));
    }

    @Test
    void unknownEnumValueIs400() throws Exception {
        submit(sample("valid.json").replace("\"single\"", "\"widowed\"")).andExpect(status().isBadRequest());
    }

    @Test
    void missingBodyIs400() throws Exception {
        mvc.perform(post("/api/v1/validations").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }
}
