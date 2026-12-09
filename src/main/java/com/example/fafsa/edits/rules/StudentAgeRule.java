package com.example.fafsa.edits.rules;

import com.example.fafsa.edits.model.Application;
import java.time.LocalDate;
import java.time.Period;
import org.springframework.stereotype.Component;

@Component
public class StudentAgeRule implements EditRule {

    static final int MINIMUM_AGE = 14;
    private static final String FIELD = "studentInfo.dateOfBirth";

    public String id() { return "EDIT-001"; }

    public String name() { return "Student Age"; }

    public Severity defaultSeverity() { return Severity.ERROR; }

    public RuleOutcome evaluate(Application app, RuleContext ctx) {
        LocalDate dob = app.studentInfo() == null ? null : app.studentInfo().dateOfBirth();
        if (dob == null) {
            return RuleOutcome.failed(new Violation(FIELD, "Student date of birth is required.",
                    "Provide the date of birth as YYYY-MM-DD."));
        }
        if (dob.isAfter(ctx.today())) {
            return RuleOutcome.failed(new Violation(FIELD, "Student date of birth is in the future.",
                    "Check the date of birth and resubmit."));
        }
        int age = Period.between(dob, ctx.today()).getYears();
        if (age < MINIMUM_AGE) {
            return RuleOutcome.failed(new Violation(FIELD,
                    "Student must be at least " + MINIMUM_AGE + " years old (calculated age: " + age + ").",
                    "Verify the date of birth. Students under " + MINIMUM_AGE + " cannot apply."));
        }
        return RuleOutcome.passed();
    }
}
