package com.depottextile.caisse.reception;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.InvoiceFile;
import com.depottextile.caisse.api.ReadLine;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.UnusedReceptionApi;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InvoiceFileViewModelTest {

    private static final Session SESSION = new Session("jeton", null, null);
    private static final UUID RECEPTION = UUID.randomUUID();
    private static final Path FILE = Path.of("facture.pdf");
    private static final InvoiceFile READ = new InvoiceFile("application/pdf", 16, 3, "DONE",
            List.of(new ReadLine("T-SHIRTS", 48, null, false), new ReadLine("JEANS", null, null, true)));

    private final List<String> asked = new ArrayList<>();
    private final List<InvoiceFile> told = new ArrayList<>();
    private final List<Runnable> waiting = new ArrayList<>();
    private Optional<InvoiceFile> known = Optional.empty();
    private InvoiceFile afterUpload = READ;
    private String refusal;
    private final UnusedReceptionApi api = new UnusedReceptionApi() {
        @Override
        public Optional<InvoiceFile> invoiceFile(Session session, UUID receptionId) {
            refuseIfAsked();
            asked.add("file " + receptionId);
            return known;
        }

        @Override
        public InvoiceFile uploadInvoice(Session session, UUID receptionId, Path file) {
            refuseIfAsked();
            asked.add("upload " + receptionId + " " + file);
            return afterUpload;
        }

        @Override
        public byte[] invoicePage(Session session, UUID receptionId, int page) {
            refuseIfAsked();
            asked.add("page " + page);
            return new byte[] {(byte) page};
        }
    };
    private final InvoiceFileViewModel model = new InvoiceFileViewModel(api, SESSION, Runnable::run, Runnable::run);

    private void refuseIfAsked() {
        if (refusal != null) {
            throw new ApiException(refusal);
        }
    }

    @Test
    void aReceptionWithoutFileShowsNothing() {
        model.open(RECEPTION);

        assertThat(asked).containsExactly("file " + RECEPTION);
        assertThat(model.pagesProperty().get()).isZero();
        assertThat(model.pageProperty().get()).isZero();
        assertThat(model.pictureProperty().get()).isNull();
        assertThat(model.placeProperty().get()).isEmpty();
    }

    @Test
    void aFileAlreadyDroppedComesBackOnItsFirstPageWithoutProposingItsLinesAgain() {
        model.whenRead(told::add);
        known = Optional.of(READ);

        model.open(RECEPTION);

        assertThat(model.pagesProperty().get()).isEqualTo(3);
        assertThat(model.pageProperty().get()).isEqualTo(1);
        assertThat(model.pictureProperty().get()).containsExactly(1);
        assertThat(model.placeProperty().get()).isEqualTo("Page 1 / 3");
        assertThat(told).isEmpty();
    }

    @Test
    void openingAnotherReceptionForgetsTheFileOfTheFirst() {
        known = Optional.of(READ);
        model.open(RECEPTION);
        known = Optional.empty();

        model.open(UUID.randomUUID());

        assertThat(model.pagesProperty().get()).isZero();
        assertThat(model.pageProperty().get()).isZero();
        assertThat(model.pictureProperty().get()).isNull();
        assertThat(model.placeProperty().get()).isEmpty();
    }

    @Test
    void aFileDroppedIsSentShownAndItsLinesAreHandedOver() {
        model.whenRead(told::add);
        model.open(RECEPTION);

        model.drop(FILE);

        assertThat(asked).contains("upload " + RECEPTION + " " + FILE, "page 1");
        assertThat(told).containsExactly(READ);
        assertThat(model.pagesProperty().get()).isEqualTo(3);
        assertThat(model.pictureProperty().get()).containsExactly(1);
        assertThat(model.noticeProperty().get()).isEqualTo("2 lignes lues : vérifiez chaque ligne à côté de"
                + " l'original et rattachez-la à une marque.");
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void aFileKeptWithoutReaderOrWithAFailedReadingSaysSoAndIsStillShown() {
        model.whenRead(told::add);
        model.open(RECEPTION);
        afterUpload = new InvoiceFile("image/png", 9, 1, "UNAVAILABLE", List.of());

        model.drop(FILE);

        assertThat(model.noticeProperty().get()).isEqualTo("Facture enregistrée. La lecture automatique n'est pas"
                + " installée ici : recopiez les lignes.");
        assertThat(model.placeProperty().get()).isEqualTo("Page 1 / 1");

        afterUpload = new InvoiceFile("image/png", 9, 1, "FAILED", List.of());
        model.drop(FILE);

        assertThat(model.messageProperty().get())
                .isEqualTo("La facture est enregistrée, mais sa lecture a échoué : recopiez les lignes.");
        assertThat(told).hasSize(2);
    }

    @Test
    void theSameNoticeIsSaidAgainForAnotherFile() {
        List<String> said = new ArrayList<>();
        model.open(RECEPTION);
        model.noticeProperty().addListener((property, before, now) -> said.add(now));

        model.drop(FILE);
        model.drop(FILE);

        assertThat(said).hasSize(3);
        assertThat(said.get(1)).isEmpty();
        assertThat(said.get(0)).isEqualTo(said.get(2));
    }

    @Test
    void thePagesAreTurnedOneByOneAndNeverPastTheEnds() {
        known = Optional.of(READ);
        model.open(RECEPTION);

        model.previousPage();
        assertThat(model.pageProperty().get()).isEqualTo(1);

        model.nextPage();
        model.nextPage();
        assertThat(model.pageProperty().get()).isEqualTo(3);
        assertThat(model.pictureProperty().get()).containsExactly(3);
        assertThat(model.placeProperty().get()).isEqualTo("Page 3 / 3");

        model.nextPage();
        assertThat(model.pageProperty().get()).isEqualTo(3);

        model.previousPage();
        assertThat(model.pictureProperty().get()).containsExactly(2);
    }

    @Test
    void aPictureThatArrivesAfterThePageWasTurnedIsDropped() {
        InvoiceFileViewModel slow = new InvoiceFileViewModel(api, SESSION, waiting::add, Runnable::run);
        known = Optional.of(READ);
        slow.open(RECEPTION);
        waiting.remove(0).run();
        slow.nextPage();

        waiting.get(0).run();
        assertThat(slow.pictureProperty().get()).isNull();
        waiting.get(1).run();

        assertThat(slow.pictureProperty().get()).containsExactly(2);
    }

    @Test
    void aPictureOfAReceptionLeftBehindIsDropped() {
        InvoiceFileViewModel slow = new InvoiceFileViewModel(api, SESSION, waiting::add, Runnable::run);
        known = Optional.of(new InvoiceFile("image/png", 9, 1, "UNAVAILABLE", List.of()));
        slow.open(RECEPTION);
        waiting.remove(0).run();
        known = Optional.empty();
        slow.open(UUID.randomUUID());

        waiting.get(0).run();

        assertThat(slow.pictureProperty().get()).isNull();
    }

    @Test
    void aRefusalIsSaidWhateverTheStepAndForgottenAtTheNextSuccess() {
        model.whenRead(told::add);
        refusal = "Accès refusé.";
        model.open(RECEPTION);
        assertThat(model.messageProperty().get()).isEqualTo("Accès refusé.");

        refusal = "Ce fichier n'est ni un PDF ni une image.";
        model.drop(FILE);
        assertThat(model.messageProperty().get()).isEqualTo("Ce fichier n'est ni un PDF ni une image.");
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(told).isEmpty();

        refusal = null;
        model.drop(FILE);
        assertThat(model.messageProperty().get()).isEmpty();

        refusal = "Cette page n'existe pas.";
        model.nextPage();
        assertThat(model.messageProperty().get()).isEqualTo("Cette page n'existe pas.");
    }

    @Test
    void theSameRefusalIsSaidAgainWhenItHappensAgain() {
        List<String> said = new ArrayList<>();
        model.open(RECEPTION);
        model.messageProperty().addListener((property, before, now) -> said.add(now));
        refusal = "Ce fichier n'est ni un PDF ni une image.";

        model.drop(FILE);
        model.drop(FILE);

        assertThat(said).containsExactly("Ce fichier n'est ni un PDF ni une image.", "",
                "Ce fichier n'est ni un PDF ni une image.");
    }

    @Test
    void aSecondFileDroppedWhileTheFirstIsBeingSentIsLeftOut() {
        InvoiceFileViewModel slow = new InvoiceFileViewModel(api, SESSION, waiting::add, Runnable::run);
        slow.open(RECEPTION);
        waiting.remove(0).run();

        slow.drop(FILE);
        slow.drop(FILE);

        assertThat(slow.busyProperty().get()).isTrue();
        assertThat(waiting).hasSize(1);
    }

    @Test
    void nothingIsShownBeforeTheScreenThreadTakesIt() {
        InvoiceFileViewModel offScreen = new InvoiceFileViewModel(api, SESSION, Runnable::run, waiting::add);
        offScreen.whenRead(told::add);
        offScreen.open(RECEPTION);
        waiting.clear();

        offScreen.drop(FILE);

        assertThat(told).isEmpty();
        assertThat(offScreen.pagesProperty().get()).isZero();
        waiting.remove(0).run();
        assertThat(told).hasSize(1);
        assertThat(offScreen.pictureProperty().get()).isNull();
        waiting.remove(0).run();
        assertThat(offScreen.pictureProperty().get()).containsExactly(1);
    }
}
