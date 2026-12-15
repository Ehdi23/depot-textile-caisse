package com.depottextile.caisse.manage;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ProductStock;
import com.depottextile.caisse.api.ProductSummary;
import com.depottextile.caisse.manage.ArticleRow.StockLevel;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ArticleRowTest {

    private static final UUID ID = UUID.randomUUID();

    @Test
    void anArticleWithNothingLeftIsOutOfStock() {
        assertThat(row(true, 3, new ProductStock(ID, 0, 0)).level()).isEqualTo(StockLevel.OUT);
    }

    @Test
    void anArticleWithOneVariantAtItsAlertThresholdIsLow() {
        assertThat(row(true, 3, new ProductStock(ID, 20, 3)).level()).isEqualTo(StockLevel.LOW);
        assertThat(row(true, 3, new ProductStock(ID, 20, 0)).level()).isEqualTo(StockLevel.LOW);
    }

    @Test
    void anArticleWhoseEveryVariantIsAboveTheThresholdIsFine() {
        assertThat(row(true, 3, new ProductStock(ID, 20, 4)).level()).isEqualTo(StockLevel.FINE);
    }

    @Test
    void anInactiveArticleRaisesNoAlertWhateverItsStock() {
        assertThat(row(false, 3, new ProductStock(ID, 0, 0)).level()).isEqualTo(StockLevel.UNKNOWN);
    }

    @Test
    void anArticleWhoseStockWasNotAnsweredShowsNoFigureAndNoAlert() {
        ArticleRow row = new ArticleRow(product(true, 3), Optional.empty());

        assertThat(row.level()).isEqualTo(StockLevel.UNKNOWN);
        assertThat(row.quantity()).isEqualTo("—");
    }

    @Test
    void theQuantityShownIsTheTotalOfTheStore() {
        assertThat(row(true, 3, new ProductStock(ID, 25, 5)).quantity()).isEqualTo("25");
    }

    private static ArticleRow row(boolean active, int threshold, ProductStock stock) {
        return new ArticleRow(product(active, threshold), Optional.of(stock));
    }

    private static ProductSummary product(boolean active, int threshold) {
        return new ProductSummary(ID, "TS-001", "T-shirt", "Hauts", "Atlas", new BigDecimal("1500.00"), active,
                threshold, 3);
    }
}
