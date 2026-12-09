package com.example.fafsa.edits.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class SsnFormatTest {

    @Test
    void nullIsNotAValidSsn() {
        assertThat(SsnFormat.isValid(null)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"123456789", "123-45-6789", "  123456789  ", "000000000"})
    void acceptsNineDigitsWithOptionalDashes(String ssn) {
        assertThat(SsnFormat.isValid(ssn)).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "12345678", "1234567890", "12-345-6789", "123-45-678", "123456789-", "abc-de-fghi",
            "123456789\n123456789", "٠١٢٣٤٥٦٧٨"})
    void rejectsEverythingElseIncludingNonAsciiDigits(String ssn) {
        assertThat(SsnFormat.isValid(ssn)).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void blankDetection(String s) {
        assertThat(SsnFormat.isBlank(s)).isTrue();
    }

    @Test
    void nonBlankIsNotBlank() {
        assertThat(SsnFormat.isBlank("x")).isFalse();
    }
}
