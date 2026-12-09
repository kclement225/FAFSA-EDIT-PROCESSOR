package com.example.fafsa.edits.engine;

public enum OverallStatus {
    VALID,
    VALID_WITH_WARNINGS,
    INVALID,
    /** At least one rule crashed and nothing worse was found, so validity cannot be confirmed. */
    INCOMPLETE
}
