package com.example.fafsa.edits.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class StateCodeRuleTest {

    private final StateCodeRule rule = new StateCodeRule();

    private RuleOutcome run(String state) { return rule.evaluate(Apps.with(b -> b.state(state)), Apps.CTX); }

    @ParameterizedTest
    @ValueSource(strings = {"CA", "ca", " Ny ", "DC", "PR", "MH"})
    void validCodesPass(String s) { assertThat(run(s).status()).isEqualTo(RuleOutcome.Status.PASSED); }

    @ParameterizedTest
    @ValueSource(strings = {"XX", "California", "C", "ZZ"})
    void invalidCodesFail(String s) { assertThat(run(s).status()).isEqualTo(RuleOutcome.Status.FAILED); }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void missingFailsAsRequired(String s) {
        assertThat(run(s).violations().get(0).message()).contains("required");
    }

    @Test void listHasExpectedSize() { assertThat(StateCodeRule.VALID).hasSize(50 + 1 + 5 + 3); }
}
