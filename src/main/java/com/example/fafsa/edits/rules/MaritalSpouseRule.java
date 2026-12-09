package com.example.fafsa.edits.rules;

import com.example.fafsa.edits.model.Application;
import com.example.fafsa.edits.model.MaritalStatus;
import com.example.fafsa.edits.model.SpouseInfo;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** If married, spouse first name, last name and SSN must be present. SSN syntax is checked by EDIT-002. */
@Component
public class MaritalSpouseRule implements EditRule {

    public String id() { return "EDIT-007"; }

    public String name() { return "Marital Status"; }

    public Severity defaultSeverity() { return Severity.ERROR; }

    public RuleOutcome evaluate(Application app, RuleContext ctx) {
        MaritalStatus status = app.maritalStatus();
        if (status == null) {
            return RuleOutcome.failed(new Violation("maritalStatus", "Marital status is required.",
                    "Provide SINGLE or MARRIED."));
        }
        if (status == MaritalStatus.SINGLE) {
            return RuleOutcome.skipped("Student is single; spouse information is not required.");
        }
        SpouseInfo s = app.spouseInfo();
        List<Violation> violations = new ArrayList<>();
        if (s == null || SsnFormat.isBlank(s.firstName())) {
            violations.add(missing("spouseInfo.firstName", "first name"));
        }
        if (s == null || SsnFormat.isBlank(s.lastName())) {
            violations.add(missing("spouseInfo.lastName", "last name"));
        }
        if (s == null || SsnFormat.isBlank(s.ssn())) {
            violations.add(missing("spouseInfo.ssn", "SSN"));
        }
        return RuleOutcome.fromViolations(violations);
    }

    private static Violation missing(String field, String label) {
        return new Violation(field, "Spouse " + label + " is required when married.",
                "Provide the spouse " + label + ", or correct the marital status.");
    }
}
