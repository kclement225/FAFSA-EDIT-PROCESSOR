package com.example.fafsa.edits.rules;

import com.example.fafsa.edits.model.Application;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Checks the student SSN, and the spouse SSN when one is supplied. Values are never echoed. */
@Component
public class SsnFormatRule implements EditRule {

    private static final String SUGGESTION = "Enter exactly 9 digits, with or without dashes (123-45-6789).";

    public String id() { return "EDIT-002"; }

    public String name() { return "SSN Format"; }

    public Severity defaultSeverity() { return Severity.ERROR; }

    public RuleOutcome evaluate(Application app, RuleContext ctx) {
        List<Violation> violations = new ArrayList<>();
        String student = app.studentInfo() == null ? null : app.studentInfo().ssn();
        if (SsnFormat.isBlank(student)) {
            violations.add(new Violation("studentInfo.ssn", "Student SSN is required.", SUGGESTION));
        } else if (!SsnFormat.isValid(student)) {
            violations.add(new Violation("studentInfo.ssn", "Student SSN is not in a valid format.", SUGGESTION));
        }
        String spouse = app.spouseInfo() == null ? null : app.spouseInfo().ssn();
        if (!SsnFormat.isBlank(spouse) && !SsnFormat.isValid(spouse)) {
            violations.add(new Violation("spouseInfo.ssn", "Spouse SSN is not in a valid format.", SUGGESTION));
        }
        return RuleOutcome.fromViolations(violations);
    }
}
