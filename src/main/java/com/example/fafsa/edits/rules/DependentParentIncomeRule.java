package com.example.fafsa.edits.rules;

import com.example.fafsa.edits.model.Application;
import com.example.fafsa.edits.model.DependencyStatus;
import org.springframework.stereotype.Component;

@Component
public class DependentParentIncomeRule implements EditRule {

    public String id() { return "EDIT-003"; }

    public String name() { return "Dependent Parent Income"; }

    public Severity defaultSeverity() { return Severity.ERROR; }

    public RuleOutcome evaluate(Application app, RuleContext ctx) {
        DependencyStatus status = app.dependencyStatus();
        if (status == null) {
            return RuleOutcome.failed(new Violation("dependencyStatus", "Dependency status is required.",
                    "Provide DEPENDENT or INDEPENDENT."));
        }
        if (status == DependencyStatus.INDEPENDENT) {
            return RuleOutcome.skipped("Student is independent; parent income is not required.");
        }
        if (app.income() == null || app.income().parentIncome() == null) {
            return RuleOutcome.failed(new Violation("income.parentIncome",
                    "Parent income is required for dependent students.",
                    "Provide parent income, or correct the dependency status if the student is independent."));
        }
        return RuleOutcome.passed();
    }
}
