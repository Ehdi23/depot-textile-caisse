package com.depottextile.caisse.manage;

import java.security.SecureRandom;
import java.util.function.IntSupplier;

/** Codes that start with 2 are kept by the barcode standard for the own use of a shop. */
public final class HouseBarcode {

    private static final int DRAWN_DIGITS = 11;
    private static final int ODD_WEIGHT = 3;
    private static final int TEN = 10;

    private static final SecureRandom RANDOM = new SecureRandom();

    private HouseBarcode() {
    }

    public static String drawn() {
        return next(() -> RANDOM.nextInt(TEN));
    }

    public static String next(IntSupplier digit) {
        StringBuilder code = new StringBuilder("2");
        for (int drawn = 0; drawn < DRAWN_DIGITS; drawn++) {
            code.append(digit.getAsInt());
        }
        int sum = 0;
        for (int place = 0; place < code.length(); place++) {
            int value = code.charAt(place) - '0';
            sum += place % 2 == 0 ? value : value * ODD_WEIGHT;
        }
        return code.append((TEN - sum % TEN) % TEN).toString();
    }
}
