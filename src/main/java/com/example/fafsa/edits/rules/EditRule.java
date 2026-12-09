package com.example.fafsa.edits.rules;

import com.example.fafsa.edits.model.Application;

/**
 * A single validation edit. Implement this and register it as a Spring bean to add a rule.
 * Rules must be stateless and thread-safe, and must not depend on other rules.
 */
public interface EditRule {

    /** Stable identifier, e.g. EDIT-001. Used for configuration and result ordering. */
    String id();

    String name();

    /** Severity used when configuration does not override it. */
    Severity defaultSeverity();

    RuleOutcome evaluate(Application application, RuleContext context);
}
