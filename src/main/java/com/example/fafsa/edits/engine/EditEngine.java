package com.example.fafsa.edits.engine;

import com.example.fafsa.edits.model.Application;
import com.example.fafsa.edits.rules.EditRule;
import com.example.fafsa.edits.rules.RuleContext;
import com.example.fafsa.edits.rules.RuleOutcome;
import com.example.fafsa.edits.rules.Severity;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Applies every enabled rule to an application and collects all results.
 * Rules are independent, so order does not affect outcomes. Results are sorted by rule id
 * so that output is stable. The engine holds no per-request state and is thread-safe.
 */
@Component
public class EditEngine {

    private static final Logger log = LoggerFactory.getLogger(EditEngine.class);

    private final List<EditRule> rules;
    private final EditProperties properties;
    private final Clock clock;

    public EditEngine(List<EditRule> rules, EditProperties properties, Clock clock) {
        this.rules = rules.stream().sorted(Comparator.comparing(EditRule::id)).toList();
        this.properties = properties;
        this.clock = clock;
        long distinct = this.rules.stream().map(EditRule::id).distinct().count();
        if (distinct != this.rules.size()) {
            throw new IllegalStateException("Duplicate rule ids registered");
        }
    }

    public ValidationReport validate(Application application) {
        RuleContext context = new RuleContext(LocalDate.now(clock));
        List<RuleResult> results = rules.stream()
                .filter(r -> properties.isEnabled(r.id()))
                .map(r -> run(r, application, context))
                .toList();
        return new ValidationReport(overallStatus(results), summarize(results), results);
    }

    private RuleResult run(EditRule rule, Application application, RuleContext context) {
        Severity severity = properties.severityFor(rule.id(), rule.defaultSeverity());
        try {
            RuleOutcome o = rule.evaluate(application, context);
            RuleResult.Status status = RuleResult.Status.valueOf(o.status().name());
            return new RuleResult(rule.id(), rule.name(), status, severity, o.violations(), o.note());
        } catch (RuntimeException e) {
            log.error("Rule {} failed unexpectedly", rule.id(), e);
            return new RuleResult(rule.id(), rule.name(), RuleResult.Status.ERRORED, severity,
                    List.of(), "Rule could not be evaluated");
        }
    }

    private static OverallStatus overallStatus(List<RuleResult> results) {
        boolean errorFailure = results.stream().anyMatch(
                r -> r.status() == RuleResult.Status.FAILED && r.severity() == Severity.ERROR);
        if (errorFailure) {
            return OverallStatus.INVALID;
        }
        if (results.stream().anyMatch(r -> r.status() == RuleResult.Status.ERRORED)) {
            return OverallStatus.INCOMPLETE;
        }
        boolean warning = results.stream().anyMatch(r -> r.status() == RuleResult.Status.FAILED);
        return warning ? OverallStatus.VALID_WITH_WARNINGS : OverallStatus.VALID;
    }

    private static ValidationReport.Summary summarize(List<RuleResult> results) {
        int passed = 0, errors = 0, warnings = 0, skipped = 0, errored = 0;
        for (RuleResult r : results) {
            switch (r.status()) {
                case PASSED -> passed++;
                case SKIPPED -> skipped++;
                case ERRORED -> errored++;
                case FAILED -> {
                    if (r.severity() == Severity.ERROR) {
                        errors++;
                    } else {
                        warnings++;
                    }
                }
            }
        }
        return new ValidationReport.Summary(passed, errors, warnings, skipped, errored);
    }
}
