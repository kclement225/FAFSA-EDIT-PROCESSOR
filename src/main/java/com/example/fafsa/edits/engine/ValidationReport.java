package com.example.fafsa.edits.engine;

import java.util.List;

public record ValidationReport(OverallStatus status, Summary summary, List<RuleResult> results) {

    public record Summary(int passed, int failedErrors, int failedWarnings, int skipped, int errored) {}
}
