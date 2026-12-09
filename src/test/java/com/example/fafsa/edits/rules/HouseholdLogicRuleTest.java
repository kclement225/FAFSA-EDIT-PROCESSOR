package com.example.fafsa.edits.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.edits.model.Household;
import org.junit.jupiter.api.Test;

class HouseholdLogicRuleTest {

    private final HouseholdLogicRule rule = new HouseholdLogicRule();

    private RuleOutcome run(Integer inHousehold, Integer inCollege) {
        return rule.evaluate(Apps.with(b -> b.household(new Household(inHousehold, inCollege))), Apps.CTX);
    }

    @Test void validPasses() { assertThat(run(4, 1).status()).isEqualTo(RuleOutcome.Status.PASSED); }

    @Test void equalCountsPass() { assertThat(run(2, 2).status()).isEqualTo(RuleOutcome.Status.PASSED); }

    @Test void zeroInCollegePasses() { assertThat(run(1, 0).status()).isEqualTo(RuleOutcome.Status.PASSED); }

    @Test void collegeExceedingHouseholdFails() {
        RuleOutcome o = run(2, 5);
        assertThat(o.status()).isEqualTo(RuleOutcome.Status.FAILED);
        assertThat(o.violations().get(0).message()).contains("5").contains("2");
    }

    @Test void householdBelowOneFails() {
        assertThat(run(0, 0).violations()).extracting(Violation::field)
                .containsExactly("household.numberInHousehold");
    }

    @Test void negativeCollegeFails() {
        assertThat(run(3, -1).violations()).extracting(Violation::field)
                .containsExactly("household.numberInCollege");
    }

    @Test void missingNumbersFail() {
        assertThat(run(null, null).violations()).hasSize(2);
        assertThat(run(3, null).violations()).extracting(Violation::field)
                .containsExactly("household.numberInCollege");
    }

    @Test void missingHouseholdSectionFails() {
        assertThat(rule.evaluate(Apps.with(b -> b.household(null)), Apps.CTX).violations()).hasSize(2);
    }
}
