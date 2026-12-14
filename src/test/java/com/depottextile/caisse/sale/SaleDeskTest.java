package com.depottextile.caisse.sale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.Article;
import com.depottextile.caisse.api.Cashier;
import com.depottextile.caisse.api.Sale;
import com.depottextile.caisse.api.Scan;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.UnusedDepotApi;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SaleDeskTest {

    private static final Session SESSION = new Session("jeton", Instant.parse("2026-12-13T20:00:00Z"),
            new Cashier(UUID.randomUUID(), "amina", "Amina", "CASHIER"));
    private static final UUID REGISTER = UUID.randomUUID();

    private final List<String> calls = new ArrayList<>();
    private Article known = new Article("T-shirt coton", "M", "Noir", new BigDecimal("1500.00"));
    private final UnusedDepotApi shop = new UnusedDepotApi() {
        @Override
        public Article article(Session session, String code) {
            calls.add("article " + session.accessToken() + " " + code);
            if (known == null) {
                throw new ApiException(404, "Aucun article ne correspond à ce code.");
            }
            return known;
        }

        @Override
        public Sale startSale(Session session, UUID registerId) {
            return new Sale(UUID.randomUUID(), "V-1", "OPEN", List.of(), BigDecimal.ZERO, null);
        }

        @Override
        public Sale scan(Session session, UUID saleId, Scan scan) {
            calls.add("scan " + scan.code());
            return new Sale(saleId, "V-1", "OPEN", List.of(), BigDecimal.ZERO, null);
        }
    };
    private final List<Runnable> onItsWay = new ArrayList<>();
    private final SaleDesk desk = new SaleDesk(shop, SESSION,
            new SaleViewModel(shop, SESSION, REGISTER, Runnable::run, Runnable::run));

    @Test
    void anArticleIsDescribedWithItsNameItsSizeItsColourAndItsPrice() {
        assertThat(desk.describe("6130000000015")).isEqualTo("T-shirt coton - M / Noir\n1 500,00 DA");
        assertThat(calls).containsExactly("article jeton 6130000000015");
    }

    @Test
    void aMissingSizeOrColourIsADashAndAnArticleWithNeitherIsItsNameAlone() {
        known = new Article("Jean droit", null, "Bleu", new BigDecimal("4200"));
        assertThat(desk.describe("A")).isEqualTo("Jean droit - - / Bleu\n4 200,00 DA");

        known = new Article("Jean droit", "40", null, new BigDecimal("4200"));
        assertThat(desk.describe("A")).isEqualTo("Jean droit - 40 / -\n4 200,00 DA");

        known = new Article("Sac", null, null, new BigDecimal("900"));
        assertThat(desk.describe("A")).isEqualTo("Sac\n900,00 DA");
    }

    @Test
    void anArticleTheServerSendsWithoutItsNameOrItsPriceIsASentenceNotABrokenLine() {
        known = new Article("Sac", null, null, null);
        assertThatThrownBy(() -> desk.describe("A")).isInstanceOf(ApiException.class)
                .hasMessage("Le serveur a répondu de façon inattendue. Réessayez.");

        known = new Article(null, "M", "Noir", new BigDecimal("900"));
        assertThatThrownBy(() -> desk.describe("A")).isInstanceOf(ApiException.class)
                .hasMessage("Le serveur a répondu de façon inattendue. Réessayez.");
    }

    @Test
    void anUnknownCodeIsRefusedWithTheSentenceOfTheServer() {
        known = null;

        assertThatThrownBy(() -> desk.describe("0000")).isInstanceOf(ApiException.class)
                .hasMessage("Aucun article ne correspond à ce code.");
    }

    @Test
    void codesValidatedWhileAnotherIsOnItsWayWaitTheirTurnInsteadOfBeingLost() {
        SaleViewModel slow = new SaleViewModel(shop, SESSION, REGISTER, onItsWay::add, Runnable::run);
        SaleDesk queued = new SaleDesk(shop, SESSION, slow);

        queued.scan("A");
        queued.scan("B");
        queued.scan("C");
        assertThat(calls).isEmpty();

        while (!onItsWay.isEmpty()) {
            onItsWay.remove(0).run();
        }

        assertThat(calls).containsExactly("scan A", "scan B", "scan C");
        assertThat(slow.busyProperty().get()).isFalse();
    }

    @Test
    void aCodeValidatedWhileATypedOneIsOnItsWayWaitsToo() {
        SaleViewModel slow = new SaleViewModel(shop, SESSION, REGISTER, onItsWay::add, Runnable::run);
        SaleDesk queued = new SaleDesk(shop, SESSION, slow);
        slow.scanProperty().set("TAPE");
        slow.scan();

        queued.scan("A");
        assertThat(calls).isEmpty();
        onItsWay.remove(0).run();
        onItsWay.remove(0).run();

        assertThat(calls).containsExactly("scan TAPE", "scan A");
    }

    @Test
    void aValidatedCodeIsScannedInTheSaleOnScreen() {
        desk.scan("6130000000015");

        assertThat(calls).containsExactly("scan 6130000000015");
    }
}
