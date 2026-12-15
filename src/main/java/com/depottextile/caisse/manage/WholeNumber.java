package com.depottextile.caisse.manage;

import java.util.OptionalInt;
import java.util.regex.Pattern;

public final class WholeNumber {

    private static final Pattern DIGITS = Pattern.compile("\\d{1,6}");

    private WholeNumber() {
    }

    public static OptionalInt parse(String typed) {
        String compact = typed == null ? "" : typed.trim();
        return DIGITS.matcher(compact).matches() ? OptionalInt.of(Integer.parseInt(compact)) : OptionalInt.empty();
    }

    public static OptionalInt parseOrZero(String typed) {
        return typed == null || typed.isBlank() ? OptionalInt.of(0) : parse(typed);
    }
}
