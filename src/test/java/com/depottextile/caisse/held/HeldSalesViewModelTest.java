package com.depottextile.caisse.held;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CashSession;
import com.depottextile.caisse.api.HeldSale;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.UnusedDepotApi;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class HeldSalesViewModelTest {

    private static final Session SESSION = new Session("jeton", null, null);
    private static final CashSession TILL = new CashSession(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
            "OPEN", BigDecimal.ZERO, null, null, null, null);
    private static final HeldSale ROBE = new HeldSale(UUID.randomUUID(), "Cliente robe", new BigDecimal("4800.00"),
            Instant.parse("2026-12-14T08:05:00Z"));
    private static final HeldSale UNNAMED = new HeldSale(UUID.randomUUID(), null, new BigDecimal("1500.00"),
            Instant.parse("2026-07-14T16:40:00Z"));

    private final FakeShop shop = new FakeShop();
    private final List<Runnable> waiting = new ArrayList<>();
    private final HeldSalesViewModel model = new HeldSalesViewModel(shop, SESSION, TILL, Runnable::run,
            Runnable::run);

    @Test
    void refreshingShowsTheHeldSalesOfTheRegisterAndEmptiesTheNameTyped() {
        shop.held.addAll(List.of(ROBE, UNNAMED));
        model.labelProperty().set("Cliente robe");

        model.refresh();

        assertThat(shop.asked).containsExactly(TILL);
        assertThat(model.getSales()).containsExactly(ROBE, UNNAMED);
        assertThat(model.titleProperty().get()).isEqualTo("Ventes en attente (2)");
        assertThat(model.labelProperty().get()).isEmpty();
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void aHeldSaleThatWasResumedLeavesTheListAtTheNextRefresh() {
        shop.held.addAll(List.of(ROBE, UNNAMED));
        model.refresh();
        shop.held.remove(ROBE);

        model.refresh();

        assertThat(model.getSales()).containsExactly(UNNAMED);
        assertThat(model.titleProperty().get()).isEqualTo("Ventes en attente (1)");
    }

    @Test
    void aRefreshThatFailsKeepsTheListAndSaysWhyUntilTheNextOneSucceeds() {
        shop.held.add(ROBE);
        model.refresh();
        shop.refusal = "Le serveur de la boutique ne répond pas.";

        model.refresh();

        assertThat(model.getSales()).containsExactly(ROBE);
        assertThat(model.messageProperty().get()).isEqualTo("Le serveur de la boutique ne répond pas.");
        shop.refusal = null;
        model.refresh();
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void theListIsReadInTheBackgroundAndShownOnceTheAnswerIsThere() {
        HeldSalesViewModel slow = new HeldSalesViewModel(shop, SESSION, TILL, waiting::add, Runnable::run);
        shop.held.add(ROBE);

        slow.refresh();
        assertThat(slow.getSales()).isEmpty();
        assertThat(slow.titleProperty().get()).isEqualTo("Ventes en attente (0)");
        waiting.forEach(Runnable::run);

        assertThat(slow.getSales()).containsExactly(ROBE);
    }

    @Test
    void nothingIsShownBeforeTheScreenThreadTakesIt() {
        HeldSalesViewModel offScreen = new HeldSalesViewModel(shop, SESSION, TILL, Runnable::run, waiting::add);
        shop.held.add(ROBE);

        offScreen.refresh();
        assertThat(offScreen.getSales()).isEmpty();
        waiting.forEach(Runnable::run);
        assertThat(offScreen.getSales()).containsExactly(ROBE);

        waiting.clear();
        shop.refusal = "Le serveur de la boutique ne répond pas.";
        offScreen.refresh();
        assertThat(offScreen.messageProperty().get()).isEmpty();
        waiting.forEach(Runnable::run);
        assertThat(offScreen.messageProperty().get()).isEqualTo("Le serveur de la boutique ne répond pas.");
    }

    /** July in Algiers is one hour from UTC, when Paris and Brussels are two: a wrong zone cannot pass. */
    @Test
    void aHeldSaleIsDescribedByItsNameItsTotalAndItsTimeInAlgiers() {
        assertThat(HeldSalesViewModel.describe(ROBE)).isEqualTo("Cliente robe - 4 800,00 DA - 09:05");
        assertThat(HeldSalesViewModel.describe(UNNAMED)).isEqualTo("Sans nom - 1 500,00 DA - 17:40");
    }

    private static final class FakeShop extends UnusedDepotApi {

        private final List<HeldSale> held = new ArrayList<>();
        private final List<CashSession> asked = new ArrayList<>();
        private String refusal;

        @Override
        public List<HeldSale> heldSales(Session session, CashSession till) {
            asked.add(till);
            if (refusal != null) {
                throw new ApiException(refusal);
            }
            return List.copyOf(held);
        }
    }
}
