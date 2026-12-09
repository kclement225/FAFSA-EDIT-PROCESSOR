package com.example.fafsa.edits.engine;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * Micrometer metrics for validation. Tag values are bounded (status, rule id, severity), never
 * application data, so cardinality stays small and no PII reaches the metrics backend.
 *
 * <ul>
 *   <li>{@code fafsa.validations{status}}: applications by overall status
 *   <li>{@code fafsa.rule.failures{rule,severity}}: failed rules
 *   <li>{@code fafsa.rule.errors{rule}}: rules that crashed
 *   <li>{@code fafsa.validation.duration}: time to validate one application
 * </ul>
 */
@Component
public class ValidationMetrics {

    private final MeterRegistry registry;
    private final Timer timer;

    public ValidationMetrics(MeterRegistry registry) {
        this.registry = registry;
        this.timer = Timer.builder("fafsa.validation.duration")
                .description("Time to validate one application")
                .publishPercentileHistogram()
                .register(registry);
    }

    /** Runs the validation, times it, records the outcome and returns the report. */
    public ValidationReport time(Supplier<ValidationReport> validation) {
        ValidationReport report = timer.record(validation);
        record(report);
        return report;
    }

    private void record(ValidationReport report) {
        registry.counter("fafsa.validations", "status", report.status().name()).increment();
        for (RuleResult r : report.results()) {
            if (r.status() == RuleResult.Status.FAILED) {
                registry.counter("fafsa.rule.failures", "rule", r.ruleId(), "severity", r.severity().name()).increment();
            } else if (r.status() == RuleResult.Status.ERRORED) {
                registry.counter("fafsa.rule.errors", "rule", r.ruleId()).increment();
            }
        }
    }
}
