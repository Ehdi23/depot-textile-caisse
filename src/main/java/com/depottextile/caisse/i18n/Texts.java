package com.depottextile.caisse.i18n;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;

public final class Texts {

    private static final ResourceBundle MESSAGES = ResourceBundle.getBundle("messages", Locale.FRENCH);

    private Texts() {
    }

    public static String get(String key, Object... arguments) {
        return new MessageFormat(MESSAGES.getString(key), Locale.FRENCH).format(arguments);
    }
}
