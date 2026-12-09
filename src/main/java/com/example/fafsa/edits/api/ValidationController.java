package com.example.fafsa.edits.api;

import com.example.fafsa.edits.engine.BatchReport;
import com.example.fafsa.edits.engine.ValidationReport;
import com.example.fafsa.edits.engine.ValidationService;
import com.example.fafsa.edits.model.Application;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/validations")
public class ValidationController {

    private static final Logger log = LoggerFactory.getLogger(ValidationController.class);

    private final ValidationService service;

    public ValidationController(ValidationService service) {
        this.service = service;
    }

    /** Always 200 when validation ran, even if the application is INVALID. Malformed input is a 400. */
    @PostMapping
    public ValidationReport validate(@RequestBody Application application) {
        ValidationReport report = service.validate(application);
        // Never log the application body: it contains SSNs.
        log.info("Validated application: status={} summary={}", report.status(), report.summary());
        return report;
    }

    /** Validates up to fafsa.batch.max-size applications. Reports come back in input order. */
    @PostMapping("/batch")
    public BatchReport validateBatch(@RequestBody BatchRequest request) {
        BatchReport report = service.validateBatch(request.applications());
        log.info("Validated batch: total={} countsByStatus={}", report.total(), report.countsByStatus());
        return report;
    }
}
