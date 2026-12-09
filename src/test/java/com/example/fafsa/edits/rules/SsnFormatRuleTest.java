package com.example.fafsa.edits.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.edits.model.MaritalStatus;
import com.example.fafsa.edits.model.SpouseInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SsnFormatRuleTest {

    private final SsnFormatRule rule = new SsnFormatRule();

    @ParameterizedTest
    @ValueSource(strings = {"123456789", "123-45-6789", " 123456789 "})
    void acceptsValidFormats(String ssn) {
        assertThat(rule.evaluate(Apps.with(b -> b.ssn(ssn)), Apps.CTX).status())
                .isEqualTo(RuleOutcome.Status.PASSED);
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid", "12345678", "1234567890", "123-456-789", "12345678a", "123 45 6789"})
    void rejectsInvalidFormats(String ssn) {
        RuleOutcome o = rule.evaluate(Apps.with(b -> b.ssn(ssn)), Apps.CTX);
        assertThat(o.status()).isEqualTo(RuleOutcome.Status.FAILED);
        assertThat(o.violations().get(0).field()).isEqualTo("studentInfo.ssn");
    }

    @Test void missingSsnFails() {
        assertThat(rule.evaluate(Apps.with(b -> b.ssn(null)), Apps.CTX).violations().get(0).message())
                .contains("required");
    }

    @Test void missingStudentInfoFails() {
        assertThat(rule.evaluate(Apps.with(b -> b.student(null)), Apps.CTX).status())
                .isEqualTo(RuleOutcome.Status.FAILED);
    }

    @Test void malformedSpouseSsnFails() {
        var app = Apps.with(b -> b.mar(MaritalStatus.MARRIED).spouse(new SpouseInfo("A", "B", "bad")));
        RuleOutcome o = rule.evaluate(app, Apps.CTX);
        assertThat(o.violations()).extracting(Violation::field).containsExactly("spouseInfo.ssn");
    }

    @Test void validSpouseSsnPasses() {
        var app = Apps.with(b -> b.spouse(new SpouseInfo("A", "B", "987654321")));
        assertThat(rule.evaluate(app, Apps.CTX).status()).isEqualTo(RuleOutcome.Status.PASSED);
    }

    @Test void messagesNeverContainTheSsn() {
        RuleOutcome o = rule.evaluate(Apps.with(b -> b.ssn("secret-ssn")), Apps.CTX);
        assertThat(o.violations().toString()).doesNotContain("secret-ssn");
    }
}
