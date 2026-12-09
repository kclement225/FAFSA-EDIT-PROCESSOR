package com.example.fafsa.edits.engine;

import com.example.fafsa.edits.rules.Severity;
import com.example.fafsa.edits.rules.Violation;
import java.util.List;

/** The result of one rule for one application. */
public record RuleResult(
        String ruleId,
        String ruleName,
        Status status,
        Severity severity,
        List<Violation> violations,
        String note) {

    /** ERRORED means the rule itself crashed, so its verdict is unknown. */
    public enum Status { PASSED, FAILED, SKIPPED, ERRORED }
}
