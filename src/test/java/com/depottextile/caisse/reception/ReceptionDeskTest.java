package com.depottextile.caisse.reception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CartonScan;
import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.Reception;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.UnusedCatalogApi;
import com.depottextile.caisse.api.UnusedReceptionApi;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReceptionDeskTest {

    private static final Named ZARA = new Named(UUID.randomUUID(), "Zara");

    private final List<String> scanned = new ArrayList<>();
    private final ReceptionScanViewModel model = new ReceptionScanViewModel(new UnusedReceptionApi() {
        @Override
        public Reception reception(Session session, UUID id) {
            return new Reception(id, null, "Conteneur", "DRAFT", false, null, List.of());
        }

        @Override
        public Reception scan(Session session, UUID receptionId, CartonScan scan) {
            scanned.add(scan.code());
            return reception(session, receptionId);
        }
    }, new UnusedCatalogApi() {
        @Override
        public List<Named> names(Session session, NameKind kind) {
            return List.of(ZARA);
        }
    }, new Session("jeton", null, null), Runnable::run, Runnable::run);
    private final ReceptionDesk desk = new ReceptionDesk(model);

    @Test
    void aCartonReadByThePhoneIsDescribedWithTheBrandInHandBeforeItIsSent() {
        model.open(UUID.randomUUID());
        desk.scanning(true);
        model.brandProperty().set(" Zara ");
        model.piecesPerCartonProperty().set(" 6 ");

        assertThat(desk.describe("900001")).isEqualTo("Carton 900001\nZara · 6 pièces par carton");
    }

    @Test
    void thePhoneIsToldWhenNoBrandIsInHand() {
        model.open(UUID.randomUUID());
        desk.scanning(true);

        assertThatThrownBy(() -> desk.describe("900001")).isInstanceOf(ApiException.class)
                .hasMessage("Indiquez d'abord la marque des cartons.");
    }

    @Test
    void thePhoneIsToldWhenTheScanOfAnArrivalIsNotOnScreenAndNothingIsScanned() {
        model.open(UUID.randomUUID());
        model.brandProperty().set("Zara");

        assertThatThrownBy(() -> desk.describe("900001")).isInstanceOf(ApiException.class)
                .hasMessage("Ouvrez d'abord un arrivage à l'étape du scan des cartons.");
        desk.scan("900001");

        assertThat(scanned).isEmpty();
        assertThat(model.codeProperty().get()).isEmpty();
    }

    @Test
    void aCartonValidatedOnThePhoneIsScannedLikeOneTypedOnTheScreen() {
        model.open(UUID.randomUUID());
        model.brandProperty().set("Zara");
        desk.scanning(true);

        desk.scan("900001");

        assertThat(scanned).containsExactly("900001");
    }

    @Test
    void leavingTheScanStopsThePhoneAgain() {
        model.open(UUID.randomUUID());
        model.brandProperty().set("Zara");
        desk.scanning(true);
        desk.scanning(false);

        desk.scan("900001");

        assertThat(scanned).isEmpty();
    }

    @Test
    void theBrandInHandWhenTheDeskIsBuiltIsKnownAtOnce() {
        model.open(UUID.randomUUID());
        model.brandProperty().set("Atlas");
        ReceptionDesk late = new ReceptionDesk(model);
        late.scanning(true);

        assertThat(late.describe("9")).isEqualTo("Carton 9\nAtlas · 12 pièces par carton");
    }
}
