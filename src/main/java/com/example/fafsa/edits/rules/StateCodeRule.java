package com.example.fafsa.edits.rules;

import com.example.fafsa.edits.model.Application;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Accepts the 50 states, DC, US territories and the freely associated states used on the FAFSA. */
@Component
public class StateCodeRule implements EditRule {

    static final Set<String> VALID = Set.of(
            "AL", "AK", "AZ", "AR", "CA", "CO", "CT", "DE", "FL", "GA", "HI", "ID", "IL", "IN", "IA",
            "KS", "KY", "LA", "ME", "MD", "MA", "MI", "MN", "MS", "MO", "MT", "NE", "NV", "NH", "NJ",
            "NM", "NY", "NC", "ND", "OH", "OK", "OR", "PA", "RI", "SC", "SD", "TN", "TX", "UT", "VT",
            "VA", "WA", "WV", "WI", "WY",
            "DC", "PR", "GU", "VI", "AS", "MP",
            "MH", "FM", "PW");

    private static final String FIELD = "stateOfResidence";

    public String id() { return "EDIT-006"; }

    public String name() { return "State Code"; }

    public Severity defaultSeverity() { return Severity.ERROR; }

    public RuleOutcome evaluate(Application app, RuleContext ctx) {
        String state = app.stateOfResidence();
        if (state == null || state.isBlank()) {
            return RuleOutcome.failed(new Violation(FIELD, "State of residence is required.",
                    "Provide a two-letter state abbreviation such as CA."));
        }
        if (!VALID.contains(state.trim().toUpperCase(Locale.ROOT))) {
            return RuleOutcome.failed(new Violation(FIELD, "'" + state + "' is not a valid US state abbreviation.",
                    "Use a two-letter code such as CA, NY or TX."));
        }
        return RuleOutcome.passed();
    }
}
