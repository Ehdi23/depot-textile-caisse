package com.depottextile.caisse.settings;

import java.util.OptionalInt;

public final class PhoneScannerPort {

    public static final String PROPERTY = "depot.phone-scanner";

    private static final int LOWEST = 1024;
    private static final int HIGHEST = 65535;

    private PhoneScannerPort() {
    }

    public static OptionalInt from(String configured) {
        if (configured == null || configured.isBlank()) {
            return OptionalInt.empty();
        }
        String typed = configured.trim();
        if (!typed.matches("\\d{1,5}") || Integer.parseInt(typed) < LOWEST || Integer.parseInt(typed) > HIGHEST) {
            throw new IllegalArgumentException(
                    PROPERTY + " must be a port between " + LOWEST + " and " + HIGHEST + ": " + typed);
        }
        return OptionalInt.of(Integer.parseInt(typed));
    }
}
