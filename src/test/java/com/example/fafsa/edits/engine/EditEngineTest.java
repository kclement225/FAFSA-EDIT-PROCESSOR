package com.example.fafsa.edits.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.fafsa.edits.model.Application;
import com.example.fafsa.edits.rules.EditRule;
import com.example.fafsa.edits.rules.RuleContext;
import com.example.fafsa.edits.rules.RuleOutcome;
import com.example.fafsa.edits.rules.Severity;
import com.example.fafsa.edits.rules.Violation;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class EditEngineTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2025-06-01T12:00:00Z"), ZoneOffset.UTC);
    private static final Application APP = new Application(null, null, null, null, null, null, null);
    private static final Violation V = new Violation("f", "bad", "fix");

    private static EditRule rule(String id, Severity sev, Function<RuleContext, RuleOutcome> fn) {
        return new EditRule() {
            public String id() { return id; }
            public String name() { return "name-" + id; }
            public Severity defaultSeverity() { return sev; }
            public RuleOutcome evaluate(Application a, RuleContext c) { return fn.apply(c); }
        };
    }

    private static EditProperties none() {
        return new EditProperties(null);
    }

    @Test
    void allPassingIsValid() {
        var engine = new EditEngine(List.of(rule("A", Severity.ERROR, c -> RuleOutcome.passed())), none(), CLOCK);
        ValidationReport r = engine.validate(APP);
        assertThat(r.status()).isEqualTo(OverallStatus.VALID);
        assertThat(r.summary().passed()).isEqualTo(1);
    }

    @Test
    void collectsAllFailuresAndDoesNotStopAtFirst() {
        var engine = new EditEngine(List.of(
                rule("B", Severity.ERROR, c -> RuleOutcome.failed(V)),
                rule("A", Severity.ERROR, c -> RuleOutcome.failed(V)),
                rule("C", Severity.ERROR, c -> RuleOutcome.passed())), none(), CLOCK);
        ValidationReport r = engine.validate(APP);
        assertThat(r.status()).isEqualTo(OverallStatus.INVALID);
        assertThat(r.results()).extracting(RuleResult::ruleId).containsExactly("A", "B", "C");
        assertThat(r.summary().failedErrors()).isEqualTo(2);
    }

    @Test
    void warningOnlyFailureGivesValidWithWarnings() {
        var engine = new EditEngine(List.of(rule("W", Severity.WARNING, c -> RuleOutcome.failed(V))), none(), CLOCK);
        ValidationReport r = engine.validate(APP);
        assertThat(r.status()).isEqualTo(OverallStatus.VALID_WITH_WARNINGS);
        assertThat(r.summary().failedWarnings()).isEqualTo(1);
    }

    @Test
    void skippedRulesAreReportedAndDoNotAffectStatus() {
        var engine = new EditEngine(List.of(rule("S", Severity.ERROR, c -> RuleOutcome.skipped("n/a"))), none(), CLOCK);
        ValidationReport r = engine.validate(APP);
        assertThat(r.status()).isEqualTo(OverallStatus.VALID);
        assertThat(r.results().get(0).note()).isEqualTo("n/a");
        assertThat(r.summary().skipped()).isEqualTo(1);
    }

    @Test
    void crashingRuleIsErroredNotSilentlyPassed() {
        var engine = new EditEngine(List.of(
                rule("X", Severity.ERROR, c -> { throw new IllegalStateException("boom"); })), none(), CLOCK);
        ValidationReport r = engine.validate(APP);
        assertThat(r.status()).isEqualTo(OverallStatus.INCOMPLETE);
        assertThat(r.results().get(0).status()).isEqualTo(RuleResult.Status.ERRORED);
        assertThat(r.summary().errored()).isEqualTo(1);
    }

    @Test
    void realFailureOutranksCrashedRule() {
        var engine = new EditEngine(List.of(
                rule("A", Severity.ERROR, c -> { throw new IllegalStateException("boom"); }),
                rule("B", Severity.ERROR, c -> RuleOutcome.failed(V))), none(), CLOCK);
        assertThat(engine.validate(APP).status()).isEqualTo(OverallStatus.INVALID);
    }

    @Test
    void configCanDisableRuleAndOverrideSeverity() {
        var props = new EditProperties(Map.of(
                "A", new EditProperties.RuleSettings(false, null),
                "B", new EditProperties.RuleSettings(null, Severity.WARNING),
                "C", new EditProperties.RuleSettings(true, null)));
        var engine = new EditEngine(List.of(
                rule("A", Severity.ERROR, c -> RuleOutcome.failed(V)),
                rule("B", Severity.ERROR, c -> RuleOutcome.failed(V)),
                rule("C", Severity.ERROR, c -> RuleOutcome.passed())), props, CLOCK);
        ValidationReport r = engine.validate(APP);
        assertThat(r.results()).extracting(RuleResult::ruleId).containsExactly("B", "C");
        assertThat(r.results().get(0).severity()).isEqualTo(Severity.WARNING);
        assertThat(r.status()).isEqualTo(OverallStatus.VALID_WITH_WARNINGS);
    }

    @Test
    void contextCarriesTodayFromClock() {
        var seen = new LocalDate[1];
        var engine = new EditEngine(List.of(rule("A", Severity.ERROR, c -> {
            seen[0] = c.today();
            return RuleOutcome.passed();
        })), none(), CLOCK);
        engine.validate(APP);
        assertThat(seen[0]).isEqualTo(LocalDate.of(2025, 6, 1));
    }

    @Test
    void duplicateRuleIdsAreRejected() {
        var rules = List.of(rule("A", Severity.ERROR, c -> RuleOutcome.passed()),
                rule("A", Severity.ERROR, c -> RuleOutcome.passed()));
        assertThatThrownBy(() -> new EditEngine(rules, none(), CLOCK)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void failedOutcomeRequiresViolation() {
        assertThatThrownBy(() -> RuleOutcome.failed(List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThat(RuleOutcome.fromViolations(List.of()).status()).isEqualTo(RuleOutcome.Status.PASSED);
    }
}
