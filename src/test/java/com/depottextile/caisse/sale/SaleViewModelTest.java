package com.depottextile.caisse.sale;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.Cashier;
import com.depottextile.caisse.api.Payment;
import com.depottextile.caisse.api.Sale;
import com.depottextile.caisse.api.SaleLine;
import com.depottextile.caisse.api.SaleLineRef;
import com.depottextile.caisse.api.Scan;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.UnusedDepotApi;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SaleViewModelTest {

    private static final Session SESSION = new Session("jeton", Instant.parse("2026-12-13T20:00:00Z"),
            new Cashier(UUID.randomUUID(), "amina", "Amina", "CASHIER"));
    private static final UUID REGISTER = UUID.randomUUID();
    private static final BigDecimal PRICE = new BigDecimal("1500.00");

    private final FakeShop shop = new FakeShop();
    private final List<Runnable> waiting = new ArrayList<>();
    private final SaleViewModel model = new SaleViewModel(shop, SESSION, REGISTER, Runnable::run, Runnable::run);

    @Test
    void theFirstScanStartsASaleOnTheRegisterAndShowsTheBasketOfTheServer() {
        model.scanProperty().set(" 6130000000017 ");

        model.scan();

        assertThat(shop.calls).containsExactly("start " + REGISTER, "scan 6130000000017");
        assertThat(model.getLines()).singleElement().satisfies(line -> {
            assertThat(line.productName()).isEqualTo("Article 6130000000017");
            assertThat(line.quantity()).isEqualTo(1);
        });
        assertThat(model.totalProperty().get()).isEqualTo("1 500,00 DA");
        assertThat(model.scanProperty().get()).isEmpty();
        assertThat(model.messageProperty().get()).isEmpty();
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(model.hasArticles()).isTrue();
        model.abandon();
        assertThat(model.hasArticles()).isFalse();
    }

    @Test
    void aCodeSentByThePhoneIsScannedWithoutTouchingWhatTheCashierIsTyping() {
        model.scanProperty().set("saisie en cours");

        model.scanned("6130000000015");

        assertThat(shop.calls).containsExactly("start " + REGISTER, "scan 6130000000015");
        assertThat(model.getLines()).singleElement()
                .satisfies(line -> assertThat(line.productName()).isEqualTo("Article 6130000000015"));
        assertThat(model.scanProperty().get()).isEqualTo("saisie en cours");
    }

    @Test
    void theExactAmountInCashIsTheTotalOfTheServerTypedTheFrenchWayAndNothingByCard() {
        scan("A");
        scan("A");
        model.cardProperty().set("500");

        model.payTheExactAmountInCash();

        assertThat(model.cashProperty().get()).isEqualTo("3000,00");
        assertThat(model.cardProperty().get()).isEmpty();
    }

    @Test
    void withoutASaleTheExactAmountIsNothingEvenAfterASaleWasAbandoned() {
        model.payTheExactAmountInCash();
        assertThat(model.cashProperty().get()).isEqualTo("0");

        scan("A");
        model.abandon();
        model.payTheExactAmountInCash();
        assertThat(model.cashProperty().get()).isEqualTo("0");
    }

    @Test
    void everyScanCarriesItsOwnRequestId() {
        scan("A");
        scan("A");

        assertThat(shop.requestIds).hasSize(2).doesNotContainNull().doesNotHaveDuplicates();
    }

    @Test
    void aScanWhoseAnswerIsLostIsSentOnceMoreWithTheSameRequestId() {
        shop.lostAnswers = 1;

        scan("A");

        assertThat(shop.calls).containsExactly("start " + REGISTER, "scan A", "scan A");
        assertThat(shop.requestIds).hasSize(2);
        assertThat(shop.requestIds.get(1)).isEqualTo(shop.requestIds.get(0));
        assertThat(model.getLines()).hasSize(1);
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void aScanLostTwiceIsSaidToTheCashierAndTheNextScanIsANewRequest() {
        shop.lostAnswers = 2;

        scan("A");

        assertThat(shop.calls).containsExactly("start " + REGISTER, "scan A", "scan A", "read");
        assertThat(model.messageProperty().get()).isEqualTo("Le serveur de la boutique ne répond pas.");
        assertThat(model.getLines()).isEmpty();
        scan("A");
        assertThat(shop.requestIds).hasSize(3);
        assertThat(shop.requestIds.get(2)).isNotEqualTo(shop.requestIds.get(0));
        assertThat(model.getLines()).hasSize(1);
    }

    @Test
    void aScanTheServerRefusesIsNotSentAgain() {
        shop.refusal = "Aucun article ne correspond à ce code.";
        shop.refusalStatus = 404;

        scan("inconnu");

        assertThat(shop.calls).filteredOn(call -> call.startsWith("scan")).hasSize(1);
        assertThat(model.messageProperty().get()).isEqualTo("Aucun article ne correspond à ce code.");
    }

    @Test
    void theNextScansGoToTheSameSaleAndAnEmptyScanSendsNothing() {
        scan("A");
        scan("B");
        scan("   ");

        assertThat(shop.calls).containsExactly("start " + REGISTER, "scan A", "scan B");
        assertThat(model.getLines()).hasSize(2);
        assertThat(model.totalProperty().get()).isEqualTo("3 000,00 DA");
    }

    @Test
    void anUnknownArticleShowsTheSentenceOfTheServerAndKeepsTheBasketAsItIs() {
        scan("A");
        shop.refusal = "Aucun article ne correspond à ce code.";

        scan("inconnu");

        assertThat(model.messageProperty().get()).isEqualTo("Aucun article ne correspond à ce code.");
        assertThat(model.getLines()).hasSize(1);
        assertThat(model.totalProperty().get()).isEqualTo("1 500,00 DA");
        assertThat(model.scanProperty().get()).isEmpty();
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(shop.calls).last().isEqualTo("read");
    }

    @Test
    void quantitiesGoUpAndDownAndTheLastPieceTakenOffRemovesTheLine() {
        scan("A");

        model.add(model.getLines().get(0));
        assertThat(model.getLines().get(0).quantity()).isEqualTo(2);
        assertThat(model.totalProperty().get()).isEqualTo("3 000,00 DA");
        model.takeOff(model.getLines().get(0));
        assertThat(model.getLines().get(0).quantity()).isEqualTo(1);
        model.takeOff(model.getLines().get(0));

        assertThat(model.getLines()).isEmpty();
        assertThat(model.totalProperty().get()).isEqualTo("0,00 DA");
        assertThat(shop.calls).endsWith("quantity 2", "quantity 1", "remove");
    }

    @Test
    void aLineIsRemovedWhateverItsQuantityAndTheOthersStay() {
        scan("A");
        scan("B");
        model.add(model.getLines().get(0));

        model.remove(model.getLines().get(0));

        assertThat(model.getLines()).singleElement().satisfies(line ->
                assertThat(line.productName()).isEqualTo("Article B"));
        assertThat(model.totalProperty().get()).isEqualTo("1 500,00 DA");
        assertThat(shop.calls).last().isEqualTo("remove");
    }

    @Test
    void payingSendsTheAmountsTypedTheFrenchWayAndAnnouncesTheChangeOfTheServer() {
        scan("A");
        model.cashProperty().set("2 000");
        model.cardProperty().set("");

        model.pay();

        assertThat(shop.calls).last().isEqualTo("pay 2000 0");
        assertThat(model.noticeProperty().get()).isEqualTo("Vente V-00000001 validée. Monnaie à rendre : 500,00 DA");
        assertThat(model.getLines()).isEmpty();
        assertThat(model.totalProperty().get()).isEqualTo("0,00 DA");
        assertThat(model.cashProperty().get()).isEmpty();
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void afterAPaidSaleTheNextScanStartsANewOne() {
        scan("A");
        model.cashProperty().set("1500");
        model.pay();

        scan("B");

        assertThat(shop.calls).filteredOn(call -> call.startsWith("start")).hasSize(2);
        assertThat(model.getLines()).singleElement().satisfies(line ->
                assertThat(line.productName()).isEqualTo("Article B"));
        assertThat(model.noticeProperty().get()).isEmpty();
    }

    @Test
    void aMixedPaymentSendsBothAmounts() {
        scan("A");
        model.cashProperty().set("500,50");
        model.cardProperty().set("1000");

        model.pay();

        assertThat(shop.calls).last().isEqualTo("pay 500.50 1000");
        assertThat(model.cashProperty().get()).isEmpty();
        assertThat(model.cardProperty().get()).isEmpty();
    }

    @Test
    void aRefusedPaymentShowsTheSentenceOfTheServerAndKeepsTheSaleAndTheAmounts() {
        scan("A");
        shop.refusal = "Paiement insuffisant : il manque 500.00.";
        model.cashProperty().set("1000");

        model.pay();

        assertThat(model.messageProperty().get()).isEqualTo("Paiement insuffisant : il manque 500.00.");
        assertThat(model.noticeProperty().get()).isEmpty();
        assertThat(model.getLines()).hasSize(1);
        assertThat(model.cashProperty().get()).isEqualTo("1000");
    }

    @Test
    void anAmountThatIsNotOneOrABasketWithoutArticleIsNotSent() {
        model.pay();
        assertThat(model.messageProperty().get()).isEqualTo("Scannez d'abord un article.");
        scan("A");
        model.cashProperty().set("deux mille");

        model.pay();

        assertThat(model.messageProperty().get()).startsWith("Montant invalide.");
        assertThat(shop.calls).noneMatch(call -> call.startsWith("pay"));
        assertThat(model.getLines()).hasSize(1);
    }

    @Test
    void abandoningEmptiesTheBasketAndDoesNothingWithoutASale() {
        model.abandon();
        assertThat(shop.calls).isEmpty();
        scan("A");

        model.abandon();

        assertThat(shop.calls).last().isEqualTo("abandon");
        assertThat(model.getLines()).isEmpty();
        assertThat(model.noticeProperty().get()).isEmpty();
        model.add(new SaleLine(UUID.randomUUID(), "x", null, null, PRICE, 1, PRICE, false));
        assertThat(shop.calls).last().isEqualTo("abandon");
    }

    @Test
    void aSecondActionWhileOneIsOnItsWaySendsNothingMore() {
        SaleViewModel slow = new SaleViewModel(shop, SESSION, REGISTER, waiting::add, Runnable::run);
        slow.scanProperty().set("A");

        slow.scan();
        assertThat(slow.busyProperty().get()).isTrue();
        slow.scanProperty().set("A");
        slow.scan();
        slow.pay();
        waiting.forEach(Runnable::run);

        assertThat(shop.calls).containsExactly("start " + REGISTER, "scan A");
        assertThat(slow.getLines()).hasSize(1);
        assertThat(slow.busyProperty().get()).isFalse();
    }

    @Test
    void theSentenceOfAnEarlierRefusalDisappearsAsSoonAsANewActionStarts() {
        SaleViewModel slow = new SaleViewModel(shop, SESSION, REGISTER, waiting::add, Runnable::run);
        slow.pay();
        assertThat(slow.messageProperty().get()).isEqualTo("Scannez d'abord un article.");
        slow.scanProperty().set("A");

        slow.scan();

        assertThat(slow.messageProperty().get()).isEmpty();
        assertThat(slow.busyProperty().get()).isTrue();
    }

    @Test
    void whenTheSaleWasClosedElsewhereTheBasketIsEmptiedWithTheSentenceOfTheServer() {
        scan("A");
        shop.refusal = "Cette vente n'est plus en cours.";
        shop.status = "ABANDONED";

        scan("B");

        assertThat(model.getLines()).isEmpty();
        assertThat(model.messageProperty().get()).isEqualTo("Cette vente n'est plus en cours.");
        shop.refusal = null;
        shop.status = "OPEN";
        scan("C");
        assertThat(shop.calls).filteredOn(call -> call.startsWith("start")).hasSize(2);
    }

    @Test
    void whenTheServerStopsAnsweringTheBasketStaysAndTheSentenceIsShown() {
        scan("A");
        shop.refusal = "Le serveur de la boutique ne répond pas.";
        shop.unreachable = true;

        scan("B");

        assertThat(model.getLines()).hasSize(1);
        assertThat(model.messageProperty().get()).isEqualTo("Le serveur de la boutique ne répond pas.");
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void aSaleThatCouldNotStartLeavesAnEmptyBasketAndTheSentence() {
        shop.startRefusal = "Aucune session n'est ouverte sur cette caisse.";

        scan("A");

        assertThat(model.getLines()).isEmpty();
        assertThat(model.messageProperty().get()).isEqualTo("Aucune session n'est ouverte sur cette caisse.");
        assertThat(shop.calls).containsExactly("start " + REGISTER);
    }

    @Test
    void aRefusalRepeatedIsAnnouncedAgainSoThatTheScreenShowsItAgain() {
        List<String> said = new ArrayList<>();
        model.messageProperty().addListener((property, before, now) -> {
            if (!now.isEmpty()) {
                said.add(now);
            }
        });

        model.cashProperty().set("abc");
        model.pay();
        model.pay();
        model.cashProperty().set("");
        model.pay();
        model.pay();
        model.hold(null);
        model.hold(null);
        scan("A");
        model.resume(UUID.randomUUID());
        model.resume(UUID.randomUUID());

        assertThat(said).hasSize(8);
        assertThat(said.subList(0, 2)).allMatch(text -> text.startsWith("Montant invalide."));
        assertThat(said.subList(2, 6)).containsOnly("Scannez d'abord un article.");
        assertThat(said.subList(6, 8)).allMatch(text -> text.startsWith("Mettez d'abord la vente en cours"));
    }

    @Test
    void theAmountDueFollowsTheTotalOfTheServerAndGoesBackToNothing() {
        assertThat(model.dueProperty().get()).isEqualByComparingTo("0");

        scan("A");
        scan("A");
        assertThat(model.dueProperty().get()).isEqualByComparingTo("3000");
        assertThat(model.totalProperty().get()).isEqualTo("3 000,00 DA");

        model.abandon();
        assertThat(model.dueProperty().get()).isEqualByComparingTo("0");
        assertThat(model.totalProperty().get()).isEqualTo("0,00 DA");
    }

    private void scan(String code) {
        model.scanProperty().set(code);
        model.scan();
    }

    private static final class FakeShop extends UnusedDepotApi {

        private final List<String> calls = new ArrayList<>();
        private final List<SaleLine> basket = new ArrayList<>();
        private final List<UUID> requestIds = new ArrayList<>();
        private int lostAnswers;
        private UUID saleId;
        private int sold;
        private String status = "OPEN";
        private String refusal;
        private int refusalStatus = 409;
        private String startRefusal;
        private boolean unreachable;

        @Override
        public Sale startSale(Session session, UUID registerId) {
            calls.add("start " + registerId);
            if (startRefusal != null) {
                throw new ApiException(startRefusal);
            }
            saleId = UUID.randomUUID();
            basket.clear();
            return answer();
        }

        @Override
        public Sale sale(Session session, UUID id) {
            calls.add("read");
            if (unreachable) {
                throw new ApiException(refusal);
            }
            return answer();
        }

        @Override
        public Sale scan(Session session, UUID id, Scan scan) {
            calls.add("scan " + scan.code());
            requestIds.add(scan.requestId());
            if (lostAnswers > 0) {
                lostAnswers--;
                throw new ApiException("Le serveur de la boutique ne répond pas.");
            }
            refuseIfAsked();
            basket.add(new SaleLine(UUID.randomUUID(), "Article " + scan.code(), "M", "Noir", PRICE, 1, PRICE,
                    false));
            return answer();
        }

        @Override
        public Sale changeQuantity(Session session, SaleLineRef line, int quantity) {
            calls.add("quantity " + quantity);
            refuseIfAsked();
            basket.replaceAll(each -> each.id().equals(line.lineId())
                    ? new SaleLine(each.id(), each.productName(), each.size(), each.colour(), PRICE, quantity,
                            PRICE.multiply(BigDecimal.valueOf(quantity)), false)
                    : each);
            return answer();
        }

        @Override
        public Sale removeLine(Session session, SaleLineRef line) {
            calls.add("remove");
            refuseIfAsked();
            basket.removeIf(each -> each.id().equals(line.lineId()));
            return answer();
        }

        @Override
        public Sale pay(Session session, UUID id, Payment payment) {
            calls.add("pay " + payment.cashReceived() + " " + payment.cardAmount());
            refuseIfAsked();
            sold++;
            BigDecimal change = payment.cashReceived().add(payment.cardAmount()).subtract(total());
            return new Sale(saleId, "V-%08d".formatted(sold), "COMPLETED", basket, total(), change);
        }

        @Override
        public Sale abandon(Session session, UUID id) {
            calls.add("abandon");
            refuseIfAsked();
            return new Sale(saleId, null, "ABANDONED", basket, total(), null);
        }

        private Sale answer() {
            return new Sale(saleId, null, status, basket, total(), null);
        }

        private BigDecimal total() {
            return basket.stream().map(SaleLine::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        private void refuseIfAsked() {
            if (refusal != null) {
                throw new ApiException(refusalStatus, refusal);
            }
        }
    }
}
