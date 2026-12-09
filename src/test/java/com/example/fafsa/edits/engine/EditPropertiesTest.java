package com.example.fafsa.edits.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.edits.rules.Severity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "fafsa.edits.rules.EDIT-002.severity=WARNING",
        "fafsa.edits.rules.EDIT-003.enabled=false"})
class EditPropertiesTest {

    @Autowired EditEngine engine;

    @Test
    void yamlOverridesReachTheEngine() {
        var report = engine.validate(new com.example.fafsa.edits.model.Application(null, null, null, null, null, null, null));
        assertThat(report.results()).extracting(RuleResult::ruleId).doesNotContain("EDIT-003");
        assertThat(report.results()).filteredOn(r -> r.ruleId().equals("EDIT-002"))
                .extracting(RuleResult::severity).containsExactly(Severity.WARNING);
    }
}
