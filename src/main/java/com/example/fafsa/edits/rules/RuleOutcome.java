package com.example.fafsa.edits.rules;

import java.util.List;

/** What a rule decided. SKIPPED means the rule does not apply to this application. */
public record RuleOutcome(Status status, List<Violation> violations, String note) {

    public enum Status { PASSED, FAILED, SKIPPED }

    public RuleOutcome {
        violations = List.copyOf(violations);
    }

    public static RuleOutcome passed() {
        return new RuleOutcome(Status.PASSED, List.of(), null);
    }

    public static RuleOutcome skipped(String reason) {
        return new RuleOutcome(Status.SKIPPED, List.of(), reason);
    }

    public static RuleOutcome failed(List<Violation> violations) {
        if (violations.isEmpty()) {
            throw new IllegalArgumentException("A failed outcome needs at least one violation");
        }
        return new RuleOutcome(Status.FAILED, violations, null);
    }

    public static RuleOutcome failed(Violation violation) {
        return failed(List.of(violation));
    }

    /** PASSED when the list is empty, otherwise FAILED. */
    public static RuleOutcome fromViolations(List<Violation> violations) {
        return violations.isEmpty() ? passed() : failed(violations);
    }
}
