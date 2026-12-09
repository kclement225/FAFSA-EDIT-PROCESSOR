package com.example.fafsa.edits.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.edits.model.MaritalStatus;
import com.example.fafsa.edits.model.SpouseInfo;
import org.junit.jupiter.api.Test;

class MaritalSpouseRuleTest {

    private final MaritalSpouseRule rule = new MaritalSpouseRule();

    private RuleOutcome married(SpouseInfo spouse) {
        return rule.evaluate(Apps.with(b -> b.mar(MaritalStatus.MARRIED).spouse(spouse)), Apps.CTX);
    }

    @Test void marriedWithFullSpousePasses() {
        assertThat(married(new SpouseInfo("A", "B", "123456789")).status()).isEqualTo(RuleOutcome.Status.PASSED);
    }

    @Test void marriedWithoutSpouseListsAllMissingFields() {
        assertThat(married(null).violations()).extracting(Violation::field)
                .containsExactly("spouseInfo.firstName", "spouseInfo.lastName", "spouseInfo.ssn");
    }

    @Test void marriedWithPartialSpouseListsOnlyMissing() {
        assertThat(married(new SpouseInfo("A", " ", null)).violations()).extracting(Violation::field)
                .containsExactly("spouseInfo.lastName", "spouseInfo.ssn");
    }

    @Test void malformedSpouseSsnIsNotThisRulesConcern() {
        assertThat(married(new SpouseInfo("A", "B", "bad")).status()).isEqualTo(RuleOutcome.Status.PASSED);
    }

    @Test void singleIsSkipped() {
        assertThat(rule.evaluate(Apps.valid(), Apps.CTX).status()).isEqualTo(RuleOutcome.Status.SKIPPED);
    }

    @Test void missingMaritalStatusFails() {
        assertThat(rule.evaluate(Apps.with(b -> b.mar(null)), Apps.CTX).status())
                .isEqualTo(RuleOutcome.Status.FAILED);
    }

    @Test void eachSpouseFieldIsCheckedIndependently() {
        assertThat(married(new SpouseInfo(null, "B", "123456789")).violations())
                .extracting(Violation::field).containsExactly("spouseInfo.firstName");
        assertThat(married(new SpouseInfo("", "B", "123456789")).violations())
                .extracting(Violation::field).containsExactly("spouseInfo.firstName");
        assertThat(married(new SpouseInfo("A", null, "123456789")).violations())
                .extracting(Violation::field).containsExactly("spouseInfo.lastName");
        assertThat(married(new SpouseInfo("A", "B", "   ")).violations())
                .extracting(Violation::field).containsExactly("spouseInfo.ssn");
    }

    @Test void spouseObjectWithAllFieldsEmptyListsAllThree() {
        assertThat(married(new SpouseInfo(null, null, null)).violations()).hasSize(3);
    }

    @Test void spouseDetailsOnASingleApplicantAreIgnored() {
        var app = Apps.with(b -> b.spouse(new SpouseInfo("A", "B", "123456789")));
        assertThat(rule.evaluate(app, Apps.CTX).status()).isEqualTo(RuleOutcome.Status.SKIPPED);
    }
}
