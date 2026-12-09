package com.example.fafsa.edits.rules;

import com.example.fafsa.edits.model.Application;
import com.example.fafsa.edits.model.Household;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class HouseholdLogicRule implements EditRule {

    public String id() { return "EDIT-005"; }

    public String name() { return "Household Logic"; }

    public Severity defaultSeverity() { return Severity.ERROR; }

    public RuleOutcome evaluate(Application app, RuleContext ctx) {
        Household h = app.household();
        List<Violation> violations = new ArrayList<>();
        if (h == null || h.numberInHousehold() == null) {
            violations.add(new Violation("household.numberInHousehold",
                    "Number in household is required.", "Provide a whole number of 1 or more."));
        } else if (h.numberInHousehold() < 1) {
            violations.add(new Violation("household.numberInHousehold",
                    "Number in household must be at least 1.", "Include the student in the count."));
        }
        if (h == null || h.numberInCollege() == null) {
            violations.add(new Violation("household.numberInCollege",
                    "Number in college is required.", "Provide a whole number of 0 or more."));
        } else if (h.numberInCollege() < 0) {
            violations.add(new Violation("household.numberInCollege",
                    "Number in college cannot be negative.", "Enter 0 or a positive number."));
        }
        if (violations.isEmpty() && h.numberInCollege() > h.numberInHousehold()) {
            violations.add(new Violation("household.numberInCollege",
                    "Number in college (" + h.numberInCollege() + ") cannot exceed number in household ("
                            + h.numberInHousehold() + ").",
                    "Lower the number in college or raise the household size."));
        }
        return RuleOutcome.fromViolations(violations);
    }
}
