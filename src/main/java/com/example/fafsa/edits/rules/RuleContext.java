package com.example.fafsa.edits.rules;

import java.time.LocalDate;

/** Request-scoped facts a rule may need, such as today's date. */
public record RuleContext(LocalDate today) {}
