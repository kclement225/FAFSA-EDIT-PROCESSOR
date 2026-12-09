package com.example.fafsa.edits.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.edits.model.DependencyStatus;
import com.example.fafsa.edits.model.Income;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class DependentParentIncomeRuleTest {

    private final DependentParentIncomeRule rule = new DependentParentIncomeRule();

    @Test void dependentWithParentIncomePasses() {
        assertThat(rule.evaluate(Apps.valid(), Apps.CTX).status()).isEqualTo(RuleOutcome.Status.PASSED);
    }

    @Test void dependentWithZeroParentIncomePasses() {
        var app = Apps.with(b -> b.income(new Income(null, BigDecimal.ZERO)));
        assertThat(rule.evaluate(app, Apps.CTX).status()).isEqualTo(RuleOutcome.Status.PASSED);
    }

    @Test void dependentWithoutParentIncomeFails() {
        var app = Apps.with(b -> b.income(new Income(BigDecimal.ONE, null)));
        assertThat(rule.evaluate(app, Apps.CTX).violations().get(0).field()).isEqualTo("income.parentIncome");
    }

    @Test void dependentWithoutIncomeSectionFails() {
        assertThat(rule.evaluate(Apps.with(b -> b.income(null)), Apps.CTX).status())
                .isEqualTo(RuleOutcome.Status.FAILED);
    }

    @Test void independentIsSkipped() {
        var app = Apps.with(b -> b.dep(DependencyStatus.INDEPENDENT).income(null));
        assertThat(rule.evaluate(app, Apps.CTX).status()).isEqualTo(RuleOutcome.Status.SKIPPED);
    }

    @Test void missingDependencyStatusFails() {
        assertThat(rule.evaluate(Apps.with(b -> b.dep(null)), Apps.CTX).status())
                .isEqualTo(RuleOutcome.Status.FAILED);
    }
}
