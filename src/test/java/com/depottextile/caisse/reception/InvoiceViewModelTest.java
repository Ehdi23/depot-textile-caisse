package com.depottextile.caisse.reception;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.Cartons;
import com.depottextile.caisse.api.InvoiceFile;
import com.depottextile.caisse.api.InvoiceLine;
import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.ReadLine;
import com.depottextile.caisse.api.Reception;
import com.depottextile.caisse.api.ReceptionLine;
import com.depottextile.caisse.api.ReceptionLine.Quantities;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.UnusedCatalogApi;
import com.depottextile.caisse.api.UnusedReceptionApi;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InvoiceViewModelTest {

    private static final Session SESSION = new Session("jeton", null, null);
    private static final UUID RECEPTION = UUID.randomUUID();
    private static final Named ZARA = new Named(UUID.randomUUID(), "Zara");
    private static final Named HAUTS = new Named(UUID.randomUUID(), "Hauts");

    private final List<ReceptionLine> lines = new ArrayList<>();
    private final List<List<InvoiceLine>> sent = new ArrayList<>();
    private final List<UUID> where = new ArrayList<>();
    private final List<String> created = new ArrayList<>();
    private final List<Reception> validated = new ArrayList<>();
    private final List<Runnable> waiting = new ArrayList<>();
    private String refusal;
    private final UnusedReceptionApi api = new UnusedReceptionApi() {
        @Override
        public Reception reception(Session session, UUID id) {
            refuseIfAsked();
            return now();
        }

        @Override
        public Reception setInvoice(Session session, UUID receptionId, List<InvoiceLine> asked) {
            refuseIfAsked();
            where.add(receptionId);
            sent.add(asked);
            return now();
        }
    };
    private final UnusedCatalogApi catalog = new UnusedCatalogApi() {
        @Override
        public List<Named> names(Session session, NameKind kind) {
            return kind == NameKind.BRAND ? List.of(ZARA) : List.of(HAUTS);
        }

        @Override
        public Named addName(Session session, NameKind kind, String name) {
            created.add(kind + " " + name);
            return new Named(UUID.randomUUID(), name);
        }
    };
    private final InvoiceViewModel model = new InvoiceViewModel(api, catalog, SESSION, Runnable::run, Runnable::run);

    private void refuseIfAsked() {
        if (refusal != null) {
            throw new ApiException(refusal);
        }
    }

    private Reception now() {
        return new Reception(RECEPTION, UUID.randomUUID(), "Conteneur", "DRAFT", true, null, List.copyOf(lines));
    }

    @Test
    void aReceptionWithoutInvoiceStartsWithOneEmptyLineAndTheNamesKnown() {
        lines.add(line(null, null, null));

        model.open(RECEPTION);

        assertThat(model.getRows()).hasSize(1);
        assertThat(model.getRows().get(0).brandProperty().get()).isEmpty();
        assertThat(model.getBrands()).containsExactly("Zara");
        assertThat(model.getCategories()).containsExactly("Hauts");
        assertThat(model.summaryProperty().get()).isEqualTo("aucune ligne · 0 pièce · 0,00 DA");
    }

    @Test
    void anInvoiceAlreadyEnteredComesBackWithItsLines() {
        lines.add(line(null, null, null));
        lines.add(line("T-SHIRTS", 48, new BigDecimal("850.00")));
        lines.add(new ReceptionLine(UUID.randomUUID(), ZARA, HAUTS, null, 2, null, new Cartons(0, 12), List.of(),
                null, new Quantities(2, 2, 0, 0), List.of()));

        model.open(RECEPTION);

        assertThat(model.getRows()).hasSize(2);
        InvoiceRow first = model.getRows().get(0);
        assertThat(first.labelProperty().get()).isEqualTo("T-SHIRTS");
        assertThat(first.brandProperty().get()).isEqualTo("Zara");
        assertThat(first.categoryProperty().get()).isEmpty();
        assertThat(first.quantityProperty().get()).isEqualTo("48");
        assertThat(first.priceProperty().get()).isEqualTo("850,00");
        InvoiceRow second = model.getRows().get(1);
        assertThat(second.labelProperty().get()).isEmpty();
        assertThat(second.categoryProperty().get()).isEqualTo("Hauts");
        assertThat(second.priceProperty().get()).isEmpty();
        assertThat(model.summaryProperty().get()).isEqualTo("2 lignes · 50 pièces · 40 800,00 DA");
    }

    @Test
    void openingAgainForgetsWhatWasTypedTheTimeBefore() {
        model.open(RECEPTION);
        model.addRow();
        model.getRows().get(0).brandProperty().set("Zara");

        model.open(RECEPTION);

        assertThat(model.getRows()).hasSize(1);
        assertThat(model.getRows().get(0).brandProperty().get()).isEmpty();
    }

    @Test
    void theSummaryFollowsWhatIsTyped() {
        model.open(RECEPTION);
        InvoiceRow row = model.getRows().get(0);
        row.quantityProperty().set("48");
        assertThat(model.summaryProperty().get()).isEqualTo("1 ligne · 48 pièces · 0,00 DA");

        row.priceProperty().set("850");
        assertThat(model.summaryProperty().get()).isEqualTo("1 ligne · 48 pièces · 40 800,00 DA");

        model.addRow();
        model.getRows().get(1).quantityProperty().set("1");
        model.getRows().get(1).priceProperty().set("10,50");
        assertThat(model.summaryProperty().get()).isEqualTo("2 lignes · 49 pièces · 40 810,50 DA");

        model.remove(model.getRows().get(0));
        assertThat(model.summaryProperty().get()).isEqualTo("1 ligne · 1 pièce · 10,50 DA");

        model.remove(model.getRows().get(0));
        assertThat(model.getRows()).hasSize(1);
        assertThat(model.summaryProperty().get()).isEqualTo("aucune ligne · 0 pièce · 0,00 DA");
    }

    @Test
    void theInvoiceIsValidatedWithItsLinesItsNamesFoundOrCreatedAndTheEmptyLinesLeftOut() {
        model.whenValidated(validated::add);
        model.open(RECEPTION);
        fill(0, " T-SHIRTS ", " zara ", " Hauts ", " 48 ", "850");
        model.addRow();
        fill(1, "", "Kenza", "", "12", "1 200,50");
        model.addRow();

        model.validate();

        assertThat(where).containsExactly(RECEPTION);
        assertThat(sent).hasSize(1);
        assertThat(sent.get(0)).hasSize(2);
        assertThat(sent.get(0).get(0)).isEqualTo(new InvoiceLine("T-SHIRTS", ZARA.id(), HAUTS.id(), 48,
                new BigDecimal("850")));
        InvoiceLine kenza = sent.get(0).get(1);
        assertThat(kenza.label()).isNull();
        assertThat(kenza.brandId()).isNotNull().isNotEqualTo(ZARA.id());
        assertThat(kenza.categoryId()).isNull();
        assertThat(kenza.quantity()).isEqualTo(12);
        assertThat(kenza.purchasePrice()).isEqualByComparingTo("1200.50");
        assertThat(created).containsExactly("BRAND Kenza");
        assertThat(model.noticeProperty().get()).isEqualTo("Facture validée : 2 lignes attendues.");
        assertThat(validated).hasSize(1);
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void anInvoiceEmptiedIsSentEmptySoThatNothingIsExpectedAnyMore() {
        model.open(RECEPTION);

        model.validate();

        assertThat(sent).containsExactly(List.of());
        assertThat(model.noticeProperty().get()).isEqualTo("Facture validée : plus aucune ligne attendue.");
    }

    @Test
    void eachMistakeIsRefusedWithoutAskingTheServerOrCreatingAName() {
        model.open(RECEPTION);
        fill(0, "T-SHIRTS", "", "", "48", "850");
        assertThat(refusalOf()).isEqualTo("Chaque ligne de la facture doit avoir une marque.");

        fill(0, "T-SHIRTS", "Kenza", "", "0", "850");
        assertThat(refusalOf()).isEqualTo("Indiquez la quantité de « T-SHIRTS ».");
        fill(0, "", "Kenza", "", "", "850");
        assertThat(refusalOf()).isEqualTo("Indiquez la quantité de « Kenza ».");

        fill(0, "T-SHIRTS", "Kenza", "", "48", "");
        assertThat(refusalOf()).isEqualTo("Indiquez le prix d'achat de « T-SHIRTS ».");
        fill(0, "T-SHIRTS", "Kenza", "", "48", "cher");
        assertThat(refusalOf()).isEqualTo("Indiquez le prix d'achat de « T-SHIRTS ».");

        assertThat(sent).isEmpty();
        assertThat(created).isEmpty();
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void aLineGivenAwayByTheSupplierIsAccepted() {
        model.open(RECEPTION);
        fill(0, "CADEAU", "Zara", "", "1", "0");

        model.validate();

        assertThat(sent.get(0).get(0).purchasePrice()).isEqualByComparingTo("0");
    }

    @Test
    void theSameRefusalAndTheSameNoticeAreSaidAgain() {
        List<String> said = new ArrayList<>();
        model.open(RECEPTION);
        model.messageProperty().addListener((property, before, now) -> said.add(now));
        model.noticeProperty().addListener((property, before, now) -> said.add(now));
        fill(0, "T-SHIRTS", "", "", "48", "850");
        model.validate();
        model.validate();
        fill(0, "T-SHIRTS", "Zara", "", "48", "850");
        model.validate();
        model.validate();

        assertThat(said).containsExactly("Chaque ligne de la facture doit avoir une marque.", "",
                "Chaque ligne de la facture doit avoir une marque.", "", "Facture validée : 1 ligne attendue.", "",
                "Facture validée : 1 ligne attendue.");
    }

    @Test
    void aRefusalOfTheServerIsSaidAndNothingIsReported() {
        model.whenValidated(validated::add);
        model.open(RECEPTION);
        fill(0, "T-SHIRTS", "Zara", "", "48", "850");
        refusal = "Des cartons sont déjà scannés sur cette facture.";

        model.validate();

        assertThat(model.messageProperty().get()).isEqualTo("Des cartons sont déjà scannés sur cette facture.");
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(validated).isEmpty();
        assertThat(model.noticeProperty().get()).isEmpty();
    }

    @Test
    void theLinesReadFromTheFileReplaceTheOnesTypedAndGuessTheBrandFromTheWordsOfTheInvoice() {
        model.open(RECEPTION);
        fill(0, "ancienne", "Zara", "", "1", "1");

        model.propose(new InvoiceFile("application/pdf", 1, 1, "DONE", List.of(
                new ReadLine("T-SHIRTS zara HOMME", 48, new BigDecimal("850.00"), false),
                new ReadLine("JEANS SAHARA", null, null, true), new ReadLine(null, 3, null, false))));

        assertThat(model.getRows()).hasSize(3);
        InvoiceRow shirts = model.getRows().get(0);
        assertThat(shirts.labelProperty().get()).isEqualTo("T-SHIRTS zara HOMME");
        assertThat(shirts.brandProperty().get()).isEqualTo("Zara");
        assertThat(shirts.quantityProperty().get()).isEqualTo("48");
        assertThat(shirts.priceProperty().get()).isEqualTo("850,00");
        assertThat(shirts.doubtfulProperty().get()).isFalse();
        InvoiceRow jeans = model.getRows().get(1);
        assertThat(jeans.brandProperty().get()).isEmpty();
        assertThat(jeans.quantityProperty().get()).isEmpty();
        assertThat(jeans.priceProperty().get()).isEmpty();
        assertThat(jeans.doubtfulProperty().get()).isTrue();
        assertThat(model.getRows().get(2).labelProperty().get()).isEmpty();
        assertThat(model.getRows().get(2).quantityProperty().get()).isEqualTo("3");
    }

    @Test
    void aFileThatWasNotReadOrReadEmptyLeavesTheLinesTyped() {
        model.open(RECEPTION);
        fill(0, "tapée", "Zara", "", "1", "1");

        model.propose(new InvoiceFile("image/png", 1, 1, "UNAVAILABLE", List.of()));
        model.propose(new InvoiceFile("image/png", 1, 1, "FAILED",
                List.of(new ReadLine("ignorée", 1, BigDecimal.ONE, false))));
        model.propose(new InvoiceFile("image/png", 1, 1, "DONE", List.of()));

        assertThat(model.getRows()).hasSize(1);
        assertThat(model.getRows().get(0).labelProperty().get()).isEqualTo("tapée");
    }

    @Test
    void aLineReadWithDoubtBlocksTheInvoiceUntilItIsConfirmedOrCorrected() {
        model.open(RECEPTION);
        model.propose(new InvoiceFile("application/pdf", 1, 1, "DONE", List.of(
                new ReadLine("JEANS", 2, new BigDecimal("2200.00"), true))));
        InvoiceRow jeans = model.getRows().get(0);
        jeans.brandProperty().set("Zara");

        assertThat(refusalOf()).isEqualTo("La ligne « JEANS » a été mal lue : vérifiez-la puis confirmez-la.");
        assertThat(sent).isEmpty();

        model.confirm(jeans);
        model.validate();
        assertThat(sent).hasSize(1);

        model.propose(new InvoiceFile("application/pdf", 1, 1, "DONE", List.of(
                new ReadLine("JEANS", 2, new BigDecimal("2200.00"), true))));
        model.getRows().get(0).brandProperty().set("Zara");
        assertThat(model.getRows().get(0).doubtfulProperty().get()).isTrue();
        model.getRows().get(0).quantityProperty().set("24");
        assertThat(model.getRows().get(0).doubtfulProperty().get()).isFalse();

        model.getRows().get(0).doubtfulProperty().set(true);
        model.getRows().get(0).priceProperty().set("2 300");
        assertThat(model.getRows().get(0).doubtfulProperty().get()).isFalse();
    }

    @Test
    void aLoadThatFailsSaysWhy() {
        refusal = "Réception introuvable.";

        model.open(RECEPTION);

        assertThat(model.messageProperty().get()).isEqualTo("Réception introuvable.");
    }

    @Test
    void aSecondClickWhileTheServerWorksSendsNothingMore() {
        InvoiceViewModel slow = new InvoiceViewModel(api, catalog, SESSION, waiting::add, Runnable::run);
        slow.open(RECEPTION);
        waiting.remove(0).run();

        slow.validate();
        slow.validate();

        assertThat(slow.busyProperty().get()).isTrue();
        assertThat(waiting).hasSize(1);
        waiting.get(0).run();
        assertThat(sent).hasSize(1);
        assertThat(slow.busyProperty().get()).isFalse();
    }

    @Test
    void nothingIsReportedBeforeTheScreenThreadTakesIt() {
        InvoiceViewModel offScreen = new InvoiceViewModel(api, catalog, SESSION, Runnable::run, waiting::add);
        offScreen.whenValidated(validated::add);
        offScreen.open(RECEPTION);
        assertThat(offScreen.getBrands()).isEmpty();
        waiting.remove(0).run();
        assertThat(offScreen.getBrands()).containsExactly("Zara");

        offScreen.validate();

        assertThat(validated).isEmpty();
        waiting.forEach(Runnable::run);
        assertThat(validated).hasSize(1);
    }

    private void fill(int row, String label, String brand, String category, String quantity, String price) {
        InvoiceRow typed = model.getRows().get(row);
        typed.labelProperty().set(label);
        typed.brandProperty().set(brand);
        typed.categoryProperty().set(category);
        typed.quantityProperty().set(quantity);
        typed.priceProperty().set(price);
    }

    private String refusalOf() {
        model.validate();
        return model.messageProperty().get();
    }

    private static ReceptionLine line(String label, Integer expected, BigDecimal price) {
        return new ReceptionLine(UUID.randomUUID(), ZARA, null, label, expected, price, new Cartons(0, 12),
                List.of(), null, new Quantities(0, 0, 0, 0), List.of());
    }
}
