package com.depottextile.caisse.sale;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.SaleLine;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChangedLinesTest {

    private static final UUID SHIRT = UUID.randomUUID();
    private static final UUID JEANS = UUID.randomUUID();
    private static final UUID DRESS = UUID.randomUUID();

    @Test
    void aLineThatWasNotThereOrWhoseQuantityMovedHasChanged() {
        List<SaleLine> before = List.of(line(SHIRT, 1), line(JEANS, 2));
        List<SaleLine> after = List.of(line(SHIRT, 2), line(JEANS, 2), line(DRESS, 1));

        assertThat(ChangedLines.between(before, after)).containsExactlyInAnyOrder(SHIRT, DRESS);
    }

    @Test
    void aQuantityThatWentDownHasChangedToo() {
        assertThat(ChangedLines.between(List.of(line(SHIRT, 3)), List.of(line(SHIRT, 2)))).containsExactly(SHIRT);
    }

    @Test
    void theSameBasketOrALineRemovedChangesNoLineLeft() {
        List<SaleLine> basket = List.of(line(SHIRT, 1), line(JEANS, 2));

        assertThat(ChangedLines.between(basket, basket)).isEmpty();
        assertThat(ChangedLines.between(basket, List.of(line(JEANS, 2)))).isEmpty();
        assertThat(ChangedLines.between(basket, List.of())).isEmpty();
    }

    @Test
    void theFirstLineOfABasketHasChanged() {
        assertThat(ChangedLines.between(List.of(), List.of(line(SHIRT, 1)))).containsExactly(SHIRT);
    }

    private static SaleLine line(UUID id, int quantity) {
        BigDecimal price = new BigDecimal("1500.00");
        return new SaleLine(id, "Article", "M", "Noir", price, quantity, price, false);
    }
}
