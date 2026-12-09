package com.example.fafsa.edits.rules;

/** One problem found by a rule: where, what, and how to fix it. */
public record Violation(String field, String message, String suggestion) {}
