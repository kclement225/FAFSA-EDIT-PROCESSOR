package com.example.fafsa.edits.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class SecurityPropertiesTest {

    @Test
    void disabledByDefault() {
        assertThat(new SecurityProperties(null, null).enabled()).isFalse();
    }

    @Test
    void disabledNeedsNoKey() {
        assertThat(new SecurityProperties(false, null).apiKey()).isNull();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void enabledWithoutAKeyFailsFast(String key) {
        assertThatThrownBy(() -> new SecurityProperties(true, key))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("FAFSA_API_KEY");
    }

    @Test
    void enabledWithAKeyIsAccepted() {
        assertThat(new SecurityProperties(true, "k").enabled()).isTrue();
    }

    @Test
    void toStringNeverRevealsTheKey() {
        assertThat(new SecurityProperties(true, "super-secret").toString()).doesNotContain("super-secret");
    }

    @Test
    void toStringShowsWhenNoKeyIsSet() {
        assertThat(new SecurityProperties(false, null).toString()).contains("<unset>");
    }
}
