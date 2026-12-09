package com.example.fafsa.edits.engine;

import com.example.fafsa.edits.rules.Severity;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Per-rule settings from application.yml under fafsa.edits.rules.{ruleId}. */
@ConfigurationProperties(prefix = "fafsa.edits")
public record EditProperties(Map<String, RuleSettings> rules) {

    public EditProperties {
        rules = rules == null ? Map.of() : Map.copyOf(rules);
    }

    /** Both fields are optional. A missing value means "use the rule's default". */
    public record RuleSettings(Boolean enabled, Severity severity) {}

    public boolean isEnabled(String ruleId) {
        RuleSettings s = rules.get(ruleId);
        return s == null || s.enabled() == null || s.enabled();
    }

    public Severity severityFor(String ruleId, Severity defaultSeverity) {
        RuleSettings s = rules.get(ruleId);
        return s == null || s.severity() == null ? defaultSeverity : s.severity();
    }
}
