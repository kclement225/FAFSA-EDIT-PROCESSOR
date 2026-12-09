package com.example.fafsa.edits.rules;

import java.util.regex.Pattern;

/** SSN syntax check: nine digits, optionally written as AAA-GG-SSSS. */
final class SsnFormat {

    private static final Pattern VALID = Pattern.compile("^(\\d{9}|\\d{3}-\\d{2}-\\d{4})$");

    private SsnFormat() {}

    static boolean isValid(String ssn) {
        return ssn != null && VALID.matcher(ssn.trim()).matches();
    }

    static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
