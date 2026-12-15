package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.Variant;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.manage.ArticleRow.StockLevel;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record VariantRow(Variant variant, int quantity) {

    public String name() {
        return nameOf(variant.size(), variant.colour());
    }

    public static String nameOf(String size, String colour) {
        String name = Stream.of(size, colour).filter(Objects::nonNull).collect(Collectors.joining(" · "));
        return name.isEmpty() ? Texts.get("manage.variant.only") : name;
    }

    public StockLevel level(int alertThreshold) {
        if (!variant.active()) {
            return StockLevel.UNKNOWN;
        }
        if (quantity == 0) {
            return StockLevel.OUT;
        }
        return quantity <= alertThreshold ? StockLevel.LOW : StockLevel.FINE;
    }
}
