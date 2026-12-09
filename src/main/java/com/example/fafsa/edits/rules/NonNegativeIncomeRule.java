package com.example.fafsa.edits.rules;

import com.example.fafsa.edits.model.Application;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class NonNegativeIncomeRule implements EditRule {

    public String id() { return "EDIT-004"; }

    public String name() { return "Income Validation"; }

    public Severity defaultSeverity() { return Severity.ERROR; }

    public RuleOutcome evaluate(Application app, RuleContext ctx) {
        if (app.income() == null
                || (app.income().studentIncome() == null && app.income().parentIncome() == null)) {
            return RuleOutcome.skipped("No income values supplied.");
        }
        List<Violation> violations = new ArrayList<>();
        check(violations, "income.studentIncome", "Student income", app.income().studentIncome());
        check(violations, "income.parentIncome", "Parent income", app.income().parentIncome());
        return RuleOutcome.fromViolations(violations);
    }

    private static void check(List<Violation> out, String field, String label, BigDecimal value) {
        if (value != null && value.signum() < 0) {
            out.add(new Violation(field, label + " cannot be negative.",
                    "Enter 0 or a positive amount."));
        }
    }
}
