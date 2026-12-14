package com.depottextile.caisse.sale;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.Sale;
import com.depottextile.caisse.api.SaleLine;
import com.depottextile.caisse.api.Scan;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.UnusedDepotApi;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SaleHoldTest {

    private static final Session SESSION = new Session("jeton", null, null);
    private static final UUID REGISTER = UUID.randomUUID();
    private static final UUID HELD = UUID.randomUUID();
    private static final BigDecimal PRICE = new BigDecimal("1500.00");
    private static final String NO_ANSWER = "Le serveur de la boutique ne répond pas.";

    private final FakeShop shop = new FakeShop();
    private final List<Runnable> waiting = new ArrayList<>();
    private final List<String> heldSalesChanges = new ArrayList<>();
    private final SaleViewModel model = model(Runnable::run);

    @Test
    void holdingSendsTheNameEmptiesTheBasketAndTellsThatTheHeldSalesChanged() {
        scan("A");

        model.hold("Cliente robe");

        assertThat(shop.calls).last().isEqualTo("hold " + shop.started + " Cliente robe");
        assertThat(model.getLines()).isEmpty();
        assertThat(model.totalProperty().get()).isEqualTo("0,00 DA");
        assertThat(model.messageProperty().get()).isEmpty();
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(heldSalesChanges).containsExactly("after hold " + shop.started + " Cliente robe");
        scan("B");
        assertThat(shop.calls).filteredOn(call -> call.startsWith("start")).hasSize(2);
    }

    @Test
    void aBasketWithoutArticleIsNotHeld() {
        model.hold("Personne");
        assertThat(model.messageProperty().get()).isEqualTo("Scannez d'abord un article.");
        scan("A");
        shop.basket.clear();
        scan("  ");
        model.remove(new SaleLine(UUID.randomUUID(), "x", null, null, PRICE, 1, PRICE, false));

        model.hold("Personne");

        assertThat(model.messageProperty().get()).isEqualTo("Scannez d'abord un article.");
        assertThat(shop.calls).noneMatch(call -> call.startsWith("hold"));
        assertThat(heldSalesChanges).isEmpty();
    }

    @Test
    void aHoldWhoseAnswerIsLostIsReadAgainAndTheHeldSaleLeavesTheScreen() {
        scan("A");
        shop.lostAnswers = 1;
        shop.statusOnceHeld = "HELD";

        model.hold(null);

        assertThat(shop.calls).endsWith("hold " + shop.started + " null", "read " + shop.started);
        assertThat(model.getLines()).isEmpty();
        assertThat(model.messageProperty().get()).isEqualTo(NO_ANSWER);
        assertThat(heldSalesChanges).containsExactly("after read " + shop.started);
    }

    @Test
    void aRefusedHoldKeepsTheBasketAndShowsTheSentenceOfTheServer() {
        scan("A");
        shop.refusal = "Aucune session n'est ouverte sur cette caisse.";

        model.hold("Cliente robe");

        assertThat(model.getLines()).hasSize(1);
        assertThat(model.messageProperty().get()).isEqualTo("Aucune session n'est ouverte sur cette caisse.");
        assertThat(heldSalesChanges).isEmpty();
    }

    @Test
    void resumingShowsTheBasketOfTheHeldSaleAndTheNextScanGoesToIt() {
        model.resume(HELD);

        assertThat(shop.calls).containsExactly("resume " + HELD + " " + REGISTER);
        assertThat(model.getLines()).singleElement().satisfies(line ->
                assertThat(line.productName()).isEqualTo("Article en attente"));
        assertThat(model.totalProperty().get()).isEqualTo("1 500,00 DA");
        assertThat(model.messageProperty().get()).isEmpty();
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(heldSalesChanges).containsExactly("after resume " + HELD + " " + REGISTER);
        scan("B");
        assertThat(shop.calls).containsExactly("resume " + HELD + " " + REGISTER, "scan " + HELD + " B");
    }

    @Test
    void resumingRemovesTheAnnouncementOfTheSalePaidJustBefore() {
        scan("A");
        model.cashProperty().set("1500");
        model.pay();
        assertThat(model.noticeProperty().get()).startsWith("Vente V-1 validée.");
        assertThat(heldSalesChanges).isEmpty();

        model.resume(HELD);

        assertThat(model.noticeProperty().get()).isEmpty();
        assertThat(model.getLines()).hasSize(1);
    }

    @Test
    void aHeldSaleIsNotResumedWhileABasketIsOnTheScreen() {
        scan("A");

        model.resume(HELD);

        assertThat(model.messageProperty().get())
                .isEqualTo("Mettez d'abord la vente en cours en attente, ou abandonnez-la.");
        assertThat(shop.calls).noneMatch(call -> call.startsWith("resume"));
        assertThat(model.getLines()).hasSize(1);
        assertThat(heldSalesChanges).isEmpty();
    }

    @Test
    void aRefusedResumeShowsTheSentenceAndTheNextScanStartsItsOwnSale() {
        shop.refusal = "Cette vente n'est pas en attente.";

        model.resume(HELD);

        assertThat(shop.calls).containsExactly("resume " + HELD + " " + REGISTER);
        assertThat(model.getLines()).isEmpty();
        assertThat(model.messageProperty().get()).isEqualTo("Cette vente n'est pas en attente.");
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(heldSalesChanges).containsExactly("after resume " + HELD + " " + REGISTER);
        shop.refusal = null;
        scan("B");
        assertThat(shop.calls).endsWith("start " + REGISTER, "scan " + shop.started + " B");
    }

    @Test
    void aResumeWhoseAnswerIsLostIsReadAgainAndTheResumedSaleIsOnTheScreen() {
        shop.lostAnswers = 1;

        model.resume(HELD);

        assertThat(shop.calls).containsExactly("resume " + HELD + " " + REGISTER, "read " + HELD);
        assertThat(model.getLines()).hasSize(1);
        assertThat(model.messageProperty().get()).isEqualTo(NO_ANSWER);
        assertThat(heldSalesChanges).containsExactly("after read " + HELD);
        scan("B");
        assertThat(shop.calls).last().isEqualTo("scan " + HELD + " B");
    }

    @Test
    void aResumeLostBeforeItReachedTheServerLeavesTheSaleHeldAndTheScreenEmpty() {
        shop.lostAnswers = 1;
        shop.status = "HELD";

        model.resume(HELD);

        assertThat(model.getLines()).isEmpty();
        assertThat(model.messageProperty().get()).isEqualTo(NO_ANSWER);
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(heldSalesChanges).containsExactly("after read " + HELD);
        shop.status = "OPEN";
        scan("B");
        assertThat(shop.calls).endsWith("start " + REGISTER, "scan " + shop.started + " B");
    }

    @Test
    void aSecondResumeWhileOneIsOnItsWaySendsNothingMoreAndAnEarlierSentenceDisappears() {
        SaleViewModel slow = model(waiting::add);
        slow.pay();
        assertThat(slow.messageProperty().get()).isNotEmpty();

        slow.resume(HELD);
        assertThat(slow.busyProperty().get()).isTrue();
        assertThat(slow.messageProperty().get()).isEmpty();
        slow.resume(HELD);
        waiting.forEach(Runnable::run);

        assertThat(shop.calls).containsExactly("resume " + HELD + " " + REGISTER);
        assertThat(slow.busyProperty().get()).isFalse();
    }

    @Test
    void aResumeAndItsReadingBothLostLeaveTheHeldSaleAloneWhateverTheCashierDoesNext() {
        shop.lostAnswers = 1;
        shop.lostReads = 1;

        model.resume(HELD);

        assertThat(shop.calls).containsExactly("resume " + HELD + " " + REGISTER, "read " + HELD);
        assertThat(model.getLines()).isEmpty();
        assertThat(model.messageProperty().get()).isEqualTo(NO_ANSWER);
        assertThat(model.busyProperty().get()).isFalse();
        model.abandon();
        model.cashProperty().set("1500");
        model.pay();
        assertThat(shop.calls).hasSize(2);
        scan("B");
        assertThat(shop.calls).endsWith("start " + REGISTER, "scan " + shop.started + " B");
    }

    @Test
    void aSecondHoldWhileOneIsOnItsWaySendsNothingMore() {
        SaleViewModel slow = model(waiting::add);
        slow.scanProperty().set("A");
        slow.scan();
        waiting.remove(0).run();

        slow.hold("Cliente robe");
        slow.hold("Cliente robe");
        assertThat(slow.busyProperty().get()).isTrue();
        waiting.forEach(Runnable::run);

        assertThat(shop.calls).filteredOn(call -> call.startsWith("hold")).hasSize(1);
        assertThat(slow.getLines()).isEmpty();
    }

    @Test
    void nothingOfAResumeIsShownBeforeTheScreenThreadTakesIt() {
        SaleViewModel offScreen = new SaleViewModel(shop, SESSION, REGISTER, Runnable::run, waiting::add);
        offScreen.whenHeldSalesChange(() -> heldSalesChanges.add("changed"));

        offScreen.resume(HELD);

        assertThat(offScreen.getLines()).isEmpty();
        assertThat(offScreen.busyProperty().get()).isTrue();
        assertThat(heldSalesChanges).isEmpty();
        waiting.forEach(Runnable::run);
        assertThat(offScreen.getLines()).hasSize(1);
        assertThat(offScreen.busyProperty().get()).isFalse();
        assertThat(heldSalesChanges).containsExactly("changed");
    }

    @Test
    void theSentenceOfARefusedResumeIsShownByTheScreenThreadOnly() {
        SaleViewModel offScreen = new SaleViewModel(shop, SESSION, REGISTER, Runnable::run, waiting::add);
        shop.refusal = "Cette vente n'est pas en attente.";

        offScreen.resume(HELD);

        assertThat(offScreen.messageProperty().get()).isEmpty();
        assertThat(offScreen.busyProperty().get()).isTrue();
        waiting.forEach(Runnable::run);
        assertThat(offScreen.messageProperty().get()).isEqualTo("Cette vente n'est pas en attente.");
        assertThat(offScreen.busyProperty().get()).isFalse();
    }

    private SaleViewModel model(java.util.concurrent.Executor background) {
        SaleViewModel created = new SaleViewModel(shop, SESSION, REGISTER, background, Runnable::run);
        created.whenHeldSalesChange(() -> heldSalesChanges.add("after " + shop.calls.get(shop.calls.size() - 1)));
        return created;
    }

    private void scan(String code) {
        model.scanProperty().set(code);
        model.scan();
    }

    private static final class FakeShop extends UnusedDepotApi {

        private final List<String> calls = new ArrayList<>();
        private final List<SaleLine> basket = new ArrayList<>();
        private UUID started;
        private String status = "OPEN";
        private String statusOnceHeld;
        private String refusal;
        private int lostAnswers;
        private int lostReads;

        @Override
        public Sale startSale(Session session, UUID registerId) {
            calls.add("start " + registerId);
            started = UUID.randomUUID();
            basket.clear();
            return answer(started);
        }

        @Override
        public Sale sale(Session session, UUID id) {
            calls.add("read " + id);
            if (lostReads > 0) {
                lostReads--;
                throw new ApiException(NO_ANSWER);
            }
            return answer(id);
        }

        @Override
        public Sale scan(Session session, UUID id, Scan scan) {
            calls.add("scan " + id + " " + scan.code());
            basket.add(line("Article " + scan.code()));
            return answer(id);
        }

        @Override
        public Sale removeLine(Session session, com.depottextile.caisse.api.SaleLineRef line) {
            return answer(line.saleId());
        }

        @Override
        public Sale pay(Session session, UUID id, com.depottextile.caisse.api.Payment payment) {
            Sale paid = new Sale(id, "V-1", "COMPLETED", List.copyOf(basket), PRICE, BigDecimal.ZERO);
            basket.clear();
            return paid;
        }

        @Override
        public Sale hold(Session session, UUID id, String label) {
            calls.add("hold " + id + " " + label);
            if (statusOnceHeld != null) {
                status = statusOnceHeld;
            }
            refuseIfAsked();
            return new Sale(id, null, "HELD", basket, PRICE, null);
        }

        @Override
        public Sale resume(Session session, UUID id, UUID registerId) {
            calls.add("resume " + id + " " + registerId);
            basket.add(line("Article en attente"));
            refuseIfAsked();
            return answer(id);
        }

        private void refuseIfAsked() {
            if (lostAnswers > 0) {
                lostAnswers--;
                throw new ApiException(NO_ANSWER);
            }
            if (refusal != null) {
                throw new ApiException(409, refusal);
            }
        }

        private Sale answer(UUID id) {
            BigDecimal total = basket.stream().map(SaleLine::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
            return new Sale(id, null, status, basket, total, null);
        }

        private static SaleLine line(String name) {
            return new SaleLine(UUID.randomUUID(), name, "M", "Noir", PRICE, 1, PRICE, false);
        }
    }
}
