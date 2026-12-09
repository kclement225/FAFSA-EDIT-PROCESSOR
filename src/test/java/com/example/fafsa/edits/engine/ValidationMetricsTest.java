package com.example.fafsa.edits.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.edits.rules.Severity;
import com.example.fafsa.edits.rules.Violation;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import org.junit.jupiter.api.Test;

class ValidationMetricsTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final ValidationMetrics metrics = new ValidationMetrics(registry);

    private static RuleResult failed(String id, Severity sev) {
        return new RuleResult(id, "n", RuleResult.Status.FAILED, sev, List.of(new Violation("f", "m", "s")), null);
    }

    private static RuleResult passed(String id) {
        return new RuleResult(id, "n", RuleResult.Status.PASSED, Severity.ERROR, List.of(), null);
    }

    private static ValidationReport report(OverallStatus status, RuleResult... results) {
        return new ValidationReport(status, new ValidationReport.Summary(0, 0, 0, 0, 0), List.of(results));
    }

    @Test
    void countsApplicationsByOverallStatus() {
        metrics.time(() -> report(OverallStatus.VALID, passed("A")));
        metrics.time(() -> report(OverallStatus.INVALID, failed("A", Severity.ERROR)));
        metrics.time(() -> report(OverallStatus.INVALID, failed("A", Severity.ERROR)));

        assertThat(registry.counter("fafsa.validations", "status", "VALID").count()).isEqualTo(1);
        assertThat(registry.counter("fafsa.validations", "status", "INVALID").count()).isEqualTo(2);
    }

    @Test
    void countsRuleFailuresPerRuleAndSeverityButNotPasses() {
        metrics.time(() -> report(OverallStatus.INVALID,
                failed("EDIT-001", Severity.ERROR), failed("EDIT-002", Severity.WARNING), passed("EDIT-003")));

        assertThat(registry.counter("fafsa.rule.failures", "rule", "EDIT-001", "severity", "ERROR").count())
                .isEqualTo(1);
        assertThat(registry.counter("fafsa.rule.failures", "rule", "EDIT-002", "severity", "WARNING").count())
                .isEqualTo(1);
        assertThat(registry.find("fafsa.rule.failures").tag("rule", "EDIT-003").counter()).isNull();
    }

    @Test
    void countsErroredRulesSeparately() {
        var errored = new RuleResult("EDIT-009", "n", RuleResult.Status.ERRORED, Severity.ERROR, List.of(), null);
        metrics.time(() -> report(OverallStatus.INCOMPLETE, errored));
        assertThat(registry.counter("fafsa.rule.errors", "rule", "EDIT-009").count()).isEqualTo(1);
    }

    @Test
    void recordsDurationAndReturnsTheReport() {
        ValidationReport r = report(OverallStatus.VALID);
        assertThat(metrics.time(() -> r)).isSameAs(r);
        assertThat(registry.timer("fafsa.validation.duration").count()).isEqualTo(1);
    }
}
