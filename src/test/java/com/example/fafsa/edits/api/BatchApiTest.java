package com.example.fafsa.edits.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

@SpringBootTest(properties = "fafsa.batch.max-size=3")
@Import(FixedClockConfig.class)
@AutoConfigureMockMvc
class BatchApiTest {

    @Autowired MockMvc mvc;

    private ResultActions submit(String body) throws Exception {
        return mvc.perform(post("/api/v1/validations/batch").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String sample(String name) throws Exception {
        return new ClassPathResource("samples/" + name).getContentAsString(StandardCharsets.UTF_8);
    }

    private static String batch(String... apps) {
        return "{\"applications\":[" + String.join(",", apps) + "]}";
    }

    @Test
    void returnsOneReportPerApplicationInOrderWithCounts() throws Exception {
        submit(batch(sample("valid.json"), sample("invalid.json")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.countsByStatus.VALID").value(1))
                .andExpect(jsonPath("$.countsByStatus.INVALID").value(1))
                .andExpect(jsonPath("$.items[0].index").value(0))
                .andExpect(jsonPath("$.items[0].report.status").value("VALID"))
                .andExpect(jsonPath("$.items[1].index").value(1))
                .andExpect(jsonPath("$.items[1].report.status").value("INVALID"))
                .andExpect(jsonPath("$.items[1].report.results.length()").value(7));
    }

    @Test
    void emptyBatchIs400() throws Exception {
        submit(batch()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid batch"))
                .andExpect(jsonPath("$.detail").value("Batch must contain at least one application."));
    }

    @Test
    void missingApplicationsFieldIs400() throws Exception {
        submit("{}").andExpect(status().isBadRequest());
    }

    @Test
    void oversizedBatchIs400() throws Exception {
        String v = sample("valid.json");
        submit(batch(v, v, v, v)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Batch exceeds the maximum of 3 applications."));
    }

    @Test
    void nullApplicationIs400() throws Exception {
        submit(batch(sample("valid.json"), "null")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("index 1")));
    }

    @Test
    void malformedApplicationInsideBatchIs400() throws Exception {
        submit(batch(sample("valid.json").replace("2003-05-15", "nope"))).andExpect(status().isBadRequest());
    }
}
