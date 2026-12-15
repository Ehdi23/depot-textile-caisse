package com.depottextile.caisse.reception;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CartonScan;
import com.depottextile.caisse.api.Cartons;
import com.depottextile.caisse.api.LineRef;
import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.Reception;
import com.depottextile.caisse.api.ReceptionLine;
import com.depottextile.caisse.api.ReceptionLine.Quantities;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.UnusedCatalogApi;
import com.depottextile.caisse.api.UnusedReceptionApi;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReceptionScanViewModelTest {

    private static final Session SESSION = new Session("jeton", null, null);
    private static final UUID RECEPTION = UUID.randomUUID();
    private static final Named ZARA = new Named(UUID.randomUUID(), "Zara");
    private static final Named ATLAS = new Named(UUID.randomUUID(), "Atlas");
    private static final Named HAUTS = new Named(UUID.randomUUID(), "Hauts");
    private static final ReceptionLine SCANNED = line(ZARA, null, null, new Cartons(2, 12));
    private static final ReceptionLine INVOICED = line(ATLAS, HAUTS, 36, new Cartons(0, 12));

    private final FakeShop shop = new FakeShop();
    private final List<Runnable> waiting = new ArrayList<>();
    private final ReceptionScanViewModel model = new ReceptionScanViewModel(shop, shop.catalog, SESSION,
            Runnable::run, Runnable::run);

    @Test
    void openingShowsTheLinesOfTheReceptionAndOffersTheNamesKnown() {
        shop.lines.addAll(List.of(SCANNED, INVOICED));

        model.open(RECEPTION);

        assertThat(model.getLines()).containsExactly(SCANNED, INVOICED);
        assertThat(model.titleProperty().get()).isEqualTo("Conteneur");
        assertThat(model.getBrands()).containsExactly("Zara", "Atlas");
        assertThat(model.getCategories()).containsExactly("Hauts");
        assertThat(model.piecesPerCartonProperty().get()).isEqualTo("12");
        assertThat(model.summaryProperty().get()).isEqualTo("2 cartons scannés · 24 pièces · 36 attendues");
        assertThat(model.invoicedProperty().get()).isTrue();
    }

    @Test
    void aReceptionWithoutInvoiceSaysOnlyWhatWasScanned() {
        shop.invoiced = false;
        shop.lines.add(line(ZARA, null, null, new Cartons(1, 1)));

        model.open(RECEPTION);

        assertThat(model.summaryProperty().get()).isEqualTo("1 carton scanné · 1 pièce");
        assertThat(model.invoicedProperty().get()).isFalse();
    }

    @Test
    void aCartonIsScannedWithTheBrandAndTheCategoryInHandAndTheFieldIsEmptied() {
        model.open(RECEPTION);
        model.brandProperty().set(" zara ");
        model.categoryProperty().set("HAUTS");
        model.piecesPerCartonProperty().set(" 6 ");
        model.codeProperty().set("  900001 ");

        model.scan();

        assertThat(shop.scans).hasSize(1);
        CartonScan sent = shop.scans.get(0);
        assertThat(sent.requestId()).isNotNull();
        assertThat(sent.code()).isEqualTo("900001");
        assertThat(sent.brandId()).isEqualTo(ZARA.id());
        assertThat(sent.categoryId()).isEqualTo(HAUTS.id());
        assertThat(sent.piecesPerCarton()).isEqualTo(6);
        assertThat(shop.asked).containsOnly(RECEPTION);
        assertThat(model.codeProperty().get()).isEmpty();
        assertThat(model.getLines()).hasSize(1);
        assertThat(model.flashedProperty().get()).isEqualTo(model.getLines().get(0).id());
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(shop.catalog.created).isEmpty();
    }

    @Test
    void aCartonOfOnePieceIsACarton() {
        model.open(RECEPTION);
        model.brandProperty().set("Zara");
        model.piecesPerCartonProperty().set("1");
        model.codeProperty().set("900001");

        model.scan();
        model.changePieces(SCANNED, "1");

        assertThat(shop.scans.get(0).piecesPerCarton()).isEqualTo(1);
        assertThat(shop.cartons).containsExactly(new Cartons(2, 1));
    }

    @Test
    void theLineThatTheScanChangedIsTheOnePointedOutWhereverItStands() {
        shop.lines.addAll(List.of(SCANNED, INVOICED));
        model.open(RECEPTION);
        model.brandProperty().set("Atlas");
        model.codeProperty().set("900001");
        shop.scanGoesToTheSecondLine = true;

        model.scan();

        assertThat(model.getLines()).hasSize(2);
        assertThat(model.flashedProperty().get()).isEqualTo(INVOICED.id());
    }

    @Test
    void aNameCreatedTwiceInARowIsSaidTwice() {
        List<String> said = new ArrayList<>();
        model.open(RECEPTION);
        model.noticeProperty().addListener((property, before, now) -> said.add(now));
        model.brandProperty().set("Robes");
        model.categoryProperty().set("Robes");
        model.codeProperty().set("900001");

        model.scan();

        assertThat(said).containsExactly("« Robes » est créé.", "", "« Robes » est créé.");
    }

    @Test
    void aSecondChangeWhileTheServerWorksIsLeftOut() {
        ReceptionScanViewModel slow = new ReceptionScanViewModel(shop, shop.catalog, SESSION, waiting::add,
                Runnable::run);
        shop.lines.add(SCANNED);
        slow.open(RECEPTION);
        waiting.remove(0).run();

        slow.remove(SCANNED);
        slow.remove(SCANNED);
        slow.changeCartons(SCANNED, 1);

        assertThat(slow.busyProperty().get()).isTrue();
        assertThat(waiting).hasSize(1);
    }

    @Test
    void theCategoryIsOptional() {
        model.open(RECEPTION);
        model.brandProperty().set("Zara");
        model.codeProperty().set("900001");

        model.scan();

        assertThat(shop.scans.get(0).categoryId()).isNull();
    }

    @Test
    void aBrandOrACategoryTypedForTheFirstTimeIsCreatedOnceThenReused() {
        model.open(RECEPTION);
        model.brandProperty().set(" Kenza ");
        model.categoryProperty().set("Robes");
        model.codeProperty().set("900001");
        model.scan();
        model.codeProperty().set("900002");
        model.brandProperty().set("KENZA");

        model.scan();

        assertThat(shop.catalog.created).containsExactly("BRAND Kenza", "CATEGORY Robes");
        assertThat(shop.scans.get(0).brandId()).isEqualTo(shop.scans.get(1).brandId()).isNotNull();
        assertThat(model.getBrands()).containsExactly("Zara", "Atlas", "Kenza");
        assertThat(model.getCategories()).containsExactly("Hauts", "Robes");
        assertThat(model.noticeProperty().get()).isEqualTo("« Robes » est créé.");
    }

    @Test
    void scanningWithoutBrandOrWithoutPiecesIsRefusedAndTheCodeStaysToBeSentAgain() {
        model.open(RECEPTION);
        model.codeProperty().set("900001");

        model.scan();
        assertThat(model.messageProperty().get()).isEqualTo("Indiquez d'abord la marque des cartons.");

        model.brandProperty().set("Zara");
        model.piecesPerCartonProperty().set("0");
        model.scan();
        assertThat(model.messageProperty().get()).isEqualTo("Indiquez le nombre de pièces par carton.");
        model.piecesPerCartonProperty().set("douze");
        model.scan();

        assertThat(shop.scans).isEmpty();
        assertThat(model.codeProperty().get()).isEqualTo("900001");
    }

    @Test
    void anEmptyCodeIsNotAScan() {
        model.open(RECEPTION);
        model.brandProperty().set("Zara");
        model.codeProperty().set("   ");

        model.scan();

        assertThat(shop.scans).isEmpty();
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void cartonsScannedWhileTheServerWorksWaitTheirTurnWithTheBrandTheyWereScannedUnder() {
        ReceptionScanViewModel slow = new ReceptionScanViewModel(shop, shop.catalog, SESSION, waiting::add,
                Runnable::run);
        slow.open(RECEPTION);
        waiting.remove(0).run();
        slow.brandProperty().set("Zara");
        slow.codeProperty().set("900001");
        slow.scan();
        slow.brandProperty().set("Atlas");
        slow.codeProperty().set("900002");
        slow.scan();

        assertThat(slow.busyProperty().get()).isTrue();
        assertThat(waiting).hasSize(1);
        waiting.remove(0).run();
        assertThat(waiting).hasSize(1);
        waiting.remove(0).run();

        assertThat(shop.scans).extracting(CartonScan::code).containsExactly("900001", "900002");
        assertThat(shop.scans).extracting(CartonScan::brandId).containsExactly(ZARA.id(), ATLAS.id());
        assertThat(shop.scans.get(0).requestId()).isNotEqualTo(shop.scans.get(1).requestId());
        assertThat(slow.busyProperty().get()).isFalse();
        assertThat(waiting).isEmpty();
    }

    @Test
    void aScanWhoseAnswerIsLostIsSentOnceMoreWithTheSameIdentifier() {
        model.open(RECEPTION);
        model.brandProperty().set("Zara");
        model.codeProperty().set("900001");
        shop.lostAnswers = 1;

        model.scan();

        assertThat(shop.attempts).hasSize(2);
        assertThat(shop.attempts.get(0)).isEqualTo(shop.attempts.get(1));
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void aRefusedScanIsSaidAndTheCartonsWaitingBehindItAreDropped() {
        ReceptionScanViewModel slow = new ReceptionScanViewModel(shop, shop.catalog, SESSION, waiting::add,
                Runnable::run);
        slow.open(RECEPTION);
        waiting.remove(0).run();
        slow.brandProperty().set("Zara");
        slow.codeProperty().set("900001");
        slow.scan();
        slow.codeProperty().set("900002");
        slow.scan();
        shop.refusal = "Cette réception est déjà validée.";

        waiting.remove(0).run();

        assertThat(slow.messageProperty().get()).isEqualTo("Cette réception est déjà validée.");
        assertThat(slow.busyProperty().get()).isFalse();
        assertThat(waiting).isEmpty();
        assertThat(shop.scans).isEmpty();

        shop.refusal = null;
        slow.codeProperty().set("900003");
        slow.scan();
        waiting.remove(0).run();

        assertThat(shop.scans).extracting(CartonScan::code).containsExactly("900003");
        assertThat(slow.messageProperty().get()).isEmpty();
    }

    @Test
    void theSameRefusalIsSaidAgainWhenTheSameMistakeIsMadeAgain() {
        List<String> said = new ArrayList<>();
        model.open(RECEPTION);
        model.messageProperty().addListener((property, before, now) -> said.add(now));
        model.codeProperty().set("900001");

        model.scan();
        model.scan();

        assertThat(said).containsExactly("Indiquez d'abord la marque des cartons.", "",
                "Indiquez d'abord la marque des cartons.");
    }

    @Test
    void oneCartonMoreOrLessIsSetOnTheLineWithItsPiecesPerCarton() {
        shop.lines.addAll(List.of(SCANNED, INVOICED));
        model.open(RECEPTION);

        model.changeCartons(SCANNED, 1);
        model.changeCartons(SCANNED, -1);

        assertThat(shop.cartons).containsExactly(new Cartons(3, 12), new Cartons(1, 12));
        assertThat(shop.changed).containsOnly(new LineRef(RECEPTION, SCANNED.id()));
    }

    @Test
    void aScannedLineKeepsAtLeastOneCartonAnInvoiceLineCanGoBackToNone() {
        ReceptionLine one = line(ZARA, null, null, new Cartons(1, 12));
        ReceptionLine expected = line(ATLAS, null, 36, new Cartons(1, 12));
        ReceptionLine none = line(ATLAS, null, 36, new Cartons(0, 12));

        model.open(RECEPTION);
        model.changeCartons(one, -1);
        model.changeCartons(none, -1);
        assertThat(shop.cartons).isEmpty();

        model.changeCartons(expected, -1);
        assertThat(shop.cartons).containsExactly(new Cartons(0, 12));
    }

    @Test
    void thePiecesPerCartonOfALineAreChangedOrRefusedWhenTheyAreNotAQuantity() {
        model.open(RECEPTION);

        model.changePieces(SCANNED, " 10 ");
        assertThat(shop.cartons).containsExactly(new Cartons(2, 10));

        model.changePieces(SCANNED, "0");
        model.changePieces(SCANNED, "dix");

        assertThat(shop.cartons).hasSize(1);
        assertThat(model.messageProperty().get()).isEqualTo("Indiquez le nombre de pièces par carton.");
    }

    @Test
    void theSameNumberOfPiecesAsksNothing() {
        model.open(RECEPTION);

        model.changePieces(SCANNED, "12");

        assertThat(shop.cartons).isEmpty();
    }

    @Test
    void aLineIsRemovedOnItsOwnAddress() {
        shop.lines.add(SCANNED);
        model.open(RECEPTION);

        model.remove(SCANNED);

        assertThat(shop.removed).containsExactly(new LineRef(RECEPTION, SCANNED.id()));
        assertThat(model.getLines()).isEmpty();
    }

    @Test
    void aChangeRefusedByTheServerIsSaidAndTheLinesStay() {
        shop.lines.add(SCANNED);
        model.open(RECEPTION);
        shop.refusal = "Accès refusé.";

        model.remove(SCANNED);

        assertThat(model.messageProperty().get()).isEqualTo("Accès refusé.");
        assertThat(model.getLines()).containsExactly(SCANNED);
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void aLoadThatFailsSaysWhy() {
        shop.refusal = "Réception introuvable.";

        model.open(RECEPTION);

        assertThat(model.messageProperty().get()).isEqualTo("Réception introuvable.");
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void nothingIsShownBeforeTheScreenThreadTakesIt() {
        ReceptionScanViewModel offScreen = new ReceptionScanViewModel(shop, shop.catalog, SESSION, Runnable::run,
                waiting::add);
        shop.lines.add(SCANNED);

        offScreen.open(RECEPTION);

        assertThat(offScreen.getLines()).isEmpty();
        waiting.forEach(Runnable::run);
        assertThat(offScreen.getLines()).containsExactly(SCANNED);
    }

    @Test
    void aLineSaysWhichCartonItCameFromAndWhatIsMissing() {
        ReceptionLine several = new ReceptionLine(UUID.randomUUID(), ZARA, null, null, 48, null, new Cartons(3, 12),
                List.of("900001", "900002", "900003"), null, new Quantities(48, 36, -12, 0), List.of());
        ReceptionLine one = new ReceptionLine(UUID.randomUUID(), ZARA, null, null, null, null, new Cartons(1, 12),
                List.of("900009"), null, new Quantities(12, 12, 0, 0), List.of());

        assertThat(ReceptionLines.codeOf(several)).isEqualTo("900003 +2");
        assertThat(ReceptionLines.codeOf(one)).isEqualTo("900009");
        assertThat(ReceptionLines.codeOf(INVOICED)).isEqualTo("facture");
        assertThat(ReceptionLines.expectedOf(several)).isEqualTo("48");
        assertThat(ReceptionLines.expectedOf(one)).isEqualTo("—");
        assertThat(ReceptionLines.scannedOf(several)).isEqualTo("36");
        assertThat(ReceptionLines.scannedOf(INVOICED)).isEqualTo("—");
        assertThat(ReceptionLines.differs(several)).isTrue();
        assertThat(ReceptionLines.differs(one)).isFalse();
        assertThat(ReceptionLines.differs(INVOICED)).isFalse();
        assertThat(ReceptionLines.differs(line(ATLAS, null, 36, new Cartons(3, 12)))).isFalse();
        assertThat(ReceptionLines.differs(line(ATLAS, null, 36, new Cartons(4, 12)))).isTrue();
        assertThat(ReceptionLines.categoryOf(INVOICED)).isEqualTo("Hauts");
        assertThat(ReceptionLines.categoryOf(one)).isEqualTo("à préciser au tri");
    }

    private static ReceptionLine line(Named brand, Named category, Integer expected, Cartons cartons) {
        int announced = expected != null ? expected : cartons.pieces();
        int real = cartons.count() > 0 ? cartons.pieces() : announced;
        return new ReceptionLine(UUID.randomUUID(), brand, category, null, expected, null, cartons,
                cartons.count() > 0 ? List.of("900000") : List.of(), null,
                new Quantities(announced, real, real - announced, 0), List.of());
    }

    private static final class FakeShop extends UnusedReceptionApi {

        private final List<ReceptionLine> lines = new ArrayList<>();
        private final List<CartonScan> scans = new ArrayList<>();
        private final List<UUID> attempts = new ArrayList<>();
        private final List<UUID> asked = new ArrayList<>();
        private final List<Cartons> cartons = new ArrayList<>();
        private final List<LineRef> changed = new ArrayList<>();
        private final List<LineRef> removed = new ArrayList<>();
        private final FakeCatalog catalog = new FakeCatalog(this);
        private boolean invoiced = true;
        private boolean scanGoesToTheSecondLine;
        private int lostAnswers;
        private String refusal;

        @Override
        public Reception reception(Session session, UUID id) {
            refuseIfAsked();
            asked.add(id);
            return now();
        }

        @Override
        public Reception scan(Session session, UUID receptionId, CartonScan scan) {
            attempts.add(scan.requestId());
            if (lostAnswers > 0) {
                lostAnswers--;
                throw new ApiException("Le serveur de la boutique ne répond pas.");
            }
            refuseIfAsked();
            asked.add(receptionId);
            scans.add(scan);
            if (scanGoesToTheSecondLine) {
                ReceptionLine second = lines.get(1);
                lines.set(1, new ReceptionLine(second.id(), second.brand(), second.category(), null,
                        second.expectedQuantity(), null, new Cartons(second.cartons().count() + 1, 12),
                        List.of("900001"), null, second.quantities(), List.of()));
                return now();
            }
            lines.add(0, line(ZARA, null, null, new Cartons(1, scan.piecesPerCarton())));
            return now();
        }

        @Override
        public Reception setCartons(Session session, LineRef line, Cartons wanted) {
            refuseIfAsked();
            changed.add(line);
            cartons.add(wanted);
            return now();
        }

        @Override
        public Reception removeLine(Session session, LineRef line) {
            refuseIfAsked();
            removed.add(line);
            lines.removeIf(known -> known.id().equals(line.lineId()));
            return now();
        }

        private Reception now() {
            return new Reception(RECEPTION, UUID.randomUUID(), "Conteneur", "DRAFT", invoiced, null,
                    List.copyOf(lines));
        }

        private void refuseIfAsked() {
            if (refusal != null) {
                throw new ApiException(403, refusal);
            }
        }
    }

    private static final class FakeCatalog extends UnusedCatalogApi {

        private final List<String> created = new ArrayList<>();
        private final FakeShop shop;

        private FakeCatalog(FakeShop shop) {
            this.shop = shop;
        }

        @Override
        public List<Named> names(Session session, NameKind kind) {
            shop.refuseIfAsked();
            return kind == NameKind.BRAND ? List.of(ZARA, ATLAS) : List.of(HAUTS);
        }

        @Override
        public Named addName(Session session, NameKind kind, String name) {
            created.add(kind + " " + name);
            return new Named(UUID.randomUUID(), name);
        }
    }
}
