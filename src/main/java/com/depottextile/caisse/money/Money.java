package com.depottextile.caisse.money;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** Amounts are typed and shown the French way: 5 000,50 DA. The server only knows 5000.50. */
public final class Money {

    private static final Pattern TYPED = Pattern.compile("\\d{1,10}([.,]\\d{1,2})?");

    private Money() {
    }

    public static Optional<BigDecimal> parse(String typed) {
        String compact = typed == null ? "" : typed.replaceAll("[\\s\\u00a0\\u202f]", "");
        if (!TYPED.matcher(compact).matches()) {
            return Optional.empty();
        }
        return Optional.of(new BigDecimal(compact.replace(',', '.')));
    }

    public static Optional<BigDecimal> parseOrNothing(String typed) {
        return typed == null || typed.isBlank() ? Optional.of(BigDecimal.ZERO) : parse(typed);
    }

    public static String format(BigDecimal amount) {
        return typed(amount) + " DA";
    }

    public static String typed(BigDecimal amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.FRENCH);
        symbols.setGroupingSeparator(' ');
        return new DecimalFormat("#,##0.00", symbols).format(amount);
    }
}
