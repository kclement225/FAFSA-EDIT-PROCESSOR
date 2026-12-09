package com.example.fafsa.edits.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.edits.model.Application;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class StudentAgeRuleTest {

    private final StudentAgeRule rule = new StudentAgeRule();

    private RuleOutcome run(Application a) { return rule.evaluate(a, Apps.CTX); }

    @Test void adultPasses() {
        assertThat(run(Apps.valid()).status()).isEqualTo(RuleOutcome.Status.PASSED);
    }

    @Test void turningFourteenTodayPasses() {
        assertThat(run(Apps.with(b -> b.dob(LocalDate.of(2011, 6, 1)))).status())
                .isEqualTo(RuleOutcome.Status.PASSED);
    }

    @Test void oneDayShortOfFourteenFails() {
        RuleOutcome o = run(Apps.with(b -> b.dob(LocalDate.of(2011, 6, 2))));
        assertThat(o.status()).isEqualTo(RuleOutcome.Status.FAILED);
        assertThat(o.violations().get(0).message()).contains("13");
    }

    @Test void missingDobFails() {
        assertThat(run(Apps.with(b -> b.dob(null))).violations().get(0).message()).contains("required");
    }

    @Test void missingStudentInfoFails() {
        assertThat(run(Apps.with(b -> b.student(null))).status()).isEqualTo(RuleOutcome.Status.FAILED);
    }

    @Test void futureDobFailsWithDistinctMessage() {
        RuleOutcome o = run(Apps.with(b -> b.dob(LocalDate.of(2030, 1, 1))));
        assertThat(o.violations().get(0).message()).contains("future");
    }
}
