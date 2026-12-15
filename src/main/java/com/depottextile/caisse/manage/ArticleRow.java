package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.ProductStock;
import com.depottextile.caisse.api.ProductSummary;
import com.depottextile.caisse.i18n.Texts;
import java.util.Optional;

public record ArticleRow(ProductSummary product, Optional<ProductStock> stock) {

    public enum StockLevel { UNKNOWN, FINE, LOW, OUT }

    public StockLevel level() {
        if (!product.active() || stock.isEmpty()) {
            return StockLevel.UNKNOWN;
        }
        if (stock.get().total() == 0) {
            return StockLevel.OUT;
        }
        return stock.get().lowest() <= product.alertThreshold() ? StockLevel.LOW : StockLevel.FINE;
    }

    public String quantity() {
        return stock.map(known -> String.valueOf(known.total())).orElse(Texts.get("manage.nothing"));
    }
}
