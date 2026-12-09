package com.example.fafsa.edits.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.edits.model.Income;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class NonNegativeIncomeRuleTest {

    private final NonNegativeIncomeRule rule = new NonNegativeIncomeRule();

    private static BigDecimal n(String v) { return v == null ? null : new BigDecimal(v); }

    private RuleOutcome run(String student, String parent) {
        return rule.evaluate(Apps.with(b -> b.income(new Income(n(student), n(parent)))), Apps.CTX);
    }

    @Test void positiveAndZeroPass() {
        assertThat(run("0", "100.50").status()).isEqualTo(RuleOutcome.Status.PASSED);
    }

    @Test void negativeStudentIncomeFails() {
        assertThat(run("-1000", "5").violations()).extracting(Violation::field)
                .containsExactly("income.studentIncome");
    }

    @Test void negativeParentIncomeFails() {
        assertThat(run("5", "-0.01").violations()).extracting(Violation::field)
                .containsExactly("income.parentIncome");
    }

    @Test void bothNegativeReportsBoth() {
        assertThat(run("-1", "-2").violations()).hasSize(2);
    }

    @Test void onlyOneValuePresentIsChecked() {
        assertThat(run(null, "10").status()).isEqualTo(RuleOutcome.Status.PASSED);
        assertThat(run("10", null).status()).isEqualTo(RuleOutcome.Status.PASSED);
    }

    @Test void noIncomeIsSkipped() {
        assertThat(run(null, null).status()).isEqualTo(RuleOutcome.Status.SKIPPED);
        assertThat(rule.evaluate(Apps.with(b -> b.income(null)), Apps.CTX).status())
                .isEqualTo(RuleOutcome.Status.SKIPPED);
    }
}
