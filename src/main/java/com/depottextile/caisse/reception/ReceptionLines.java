package com.depottextile.caisse.reception;

import com.depottextile.caisse.api.ReceptionLine;
import com.depottextile.caisse.i18n.Texts;
import java.util.List;

public final class ReceptionLines {

    private ReceptionLines() {
    }

    public static String codeOf(ReceptionLine line) {
        List<String> codes = line.cartonCodes();
        if (codes.isEmpty()) {
            return Texts.get("reception.line.invoice");
        }
        String last = codes.get(codes.size() - 1);
        return codes.size() == 1 ? last : Texts.get("reception.line.codes", last, codes.size() - 1);
    }

    public static String expectedOf(ReceptionLine line) {
        return line.expectedQuantity() == null ? Texts.get("manage.nothing") : String.valueOf(line.expectedQuantity());
    }

    public static String scannedOf(ReceptionLine line) {
        return line.cartons().count() == 0 ? Texts.get("manage.nothing") : String.valueOf(line.cartons().pieces());
    }

    public static boolean differs(ReceptionLine line) {
        return line.expectedQuantity() != null && line.cartons().count() > 0
                && line.cartons().pieces() != line.expectedQuantity();
    }

    public static String categoryOf(ReceptionLine line) {
        return line.category() == null ? Texts.get("reception.line.no-category") : line.category().name();
    }
}
