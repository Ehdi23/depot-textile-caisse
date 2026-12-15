package com.depottextile.caisse.cash;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CashMove;
import com.depottextile.caisse.api.CashSession;
import com.depottextile.caisse.api.Cashier;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.UnusedDepotApi;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CashViewModelTest {

    private static final Instant MORNING = Instant.parse("2026-12-13T08:00:00Z");
    private static final Session SESSION = new Session("jeton", MORNING.plusSeconds(3600),
            new Cashier(UUID.randomUUID(), "amina", "Amina", "CASHIER"));
    private static final UUID CASH_SESSION = UUID.randomUUID();
    private static final String UNREACHABLE = "Le serveur de la boutique ne répond pas.";

    private final FakeDrawer drawer = new FakeDrawer();
    private final List<Runnable> waiting = new ArrayList<>();
    private final List<CashSession> closed = new ArrayList<>();
    private final CashViewModel model = model(Runnable::run);

    @Test
    void takingCashOutSendsTheAmountTypedTheFrenchWayWithItsReasonAndSaysSo() {
        type("800,50", "  Achat de sacs ");

        model.takeOut();

        assertThat(drawer.moves).singleElement().satisfies(move -> {
            assertThat(move.takenOut()).isTrue();
            assertThat(move.amount()).isEqualByComparingTo("800.50");
            assertThat(move.reason()).isEqualTo("Achat de sacs");
            assertThat(move.requestId()).isNotNull();
        });
        assertThat(model.noticeProperty().get()).isEqualTo("Sortie de 800,50 DA enregistrée.");
        assertThat(model.amountProperty().get()).isEmpty();
        assertThat(model.reasonProperty().get()).isEmpty();
        assertThat(model.messageProperty().get()).isEmpty();
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void puttingCashInIsSentAsAnEntryAndSaysSo() {
        type("1 000", "Appoint");

        model.putIn();

        assertThat(drawer.moves).singleElement().satisfies(move -> assertThat(move.takenOut()).isFalse());
        assertThat(model.noticeProperty().get()).isEqualTo("Entrée de 1 000,00 DA enregistrée.");
    }

    @Test
    void anAmountThatIsNotOneOrIsZeroIsNotSent() {
        type("beaucoup", "Appoint");
        model.putIn();
        assertThat(model.messageProperty().get()).startsWith("Montant invalide.");
        type("0", "Appoint");
        model.takeOut();
        assertThat(model.messageProperty().get()).startsWith("Montant invalide.");
        type("0,00", "Appoint");
        model.takeOut();

        assertThat(drawer.moves).isEmpty();
        assertThat(model.reasonProperty().get()).isEqualTo("Appoint");
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void aMovementWithoutReasonIsNotSent() {
        type("100", "   ");

        model.takeOut();

        assertThat(drawer.moves).isEmpty();
        assertThat(model.messageProperty().get()).isEqualTo("Indiquez le motif du mouvement d'espèces.");
        assertThat(model.amountProperty().get()).isEqualTo("100");
    }

    @Test
    void aRefusedMovementShowsTheSentenceOfTheServerAndKeepsWhatWasTyped() {
        drawer.refusal = "Sortie impossible : la caisse ne contient que 300.00.";
        type("900", "Achat");

        model.takeOut();

        assertThat(model.messageProperty().get()).isEqualTo("Sortie impossible : la caisse ne contient que 300.00.");
        assertThat(model.noticeProperty().get()).isEmpty();
        assertThat(model.amountProperty().get()).isEqualTo("900");
        assertThat(model.reasonProperty().get()).isEqualTo("Achat");
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(drawer.moves).hasSize(1);
    }

    @Test
    void aMovementWhoseAnswerIsLostIsSentOnceMoreWithTheSameRequestId() {
        drawer.lostAnswers = 1;
        type("100", "Achat");

        model.takeOut();

        assertThat(drawer.moves).hasSize(2);
        assertThat(drawer.moves.get(1).requestId()).isEqualTo(drawer.moves.get(0).requestId());
        assertThat(model.noticeProperty().get()).isEqualTo("Sortie de 100,00 DA enregistrée.");
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void theSameMovementTriedAgainAfterLostAnswersKeepsItsRequestIdSoItIsNeverCountedTwice() {
        drawer.lostAnswers = 2;
        type("100", "Achat");
        model.takeOut();
        assertThat(model.messageProperty().get()).isEqualTo(UNREACHABLE);
        assertThat(model.amountProperty().get()).isEqualTo("100");

        model.takeOut();

        assertThat(drawer.moves).hasSize(3);
        assertThat(drawer.moves).extracting(CashMove::requestId).containsOnly(drawer.moves.get(0).requestId());
        assertThat(model.noticeProperty().get()).isEqualTo("Sortie de 100,00 DA enregistrée.");
    }

    @Test
    void aMovementWithAnotherReasonAfterLostAnswersIsANewRequest() {
        UUID lost = aCashOutOfOneHundredWhoseAnswersAreLost();
        type("100", "Autre achat");

        model.takeOut();

        assertThat(drawer.moves.get(2).requestId()).isNotEqualTo(lost);
    }

    @Test
    void aMovementWithAnotherAmountAfterLostAnswersIsANewRequest() {
        UUID lost = aCashOutOfOneHundredWhoseAnswersAreLost();
        type("100,50", "Achat");

        model.takeOut();

        assertThat(drawer.moves.get(2).requestId()).isNotEqualTo(lost);
        assertThat(drawer.moves.get(2).amount()).isEqualByComparingTo("100.50");
    }

    @Test
    void aMovementInTheOtherDirectionAfterLostAnswersIsANewRequest() {
        UUID lost = aCashOutOfOneHundredWhoseAnswersAreLost();

        model.putIn();

        assertThat(drawer.moves.get(2).requestId()).isNotEqualTo(lost);
        assertThat(drawer.moves.get(2).takenOut()).isFalse();
    }

    @Test
    void theSameAmountTypedAnotherWayIsStillTheSameMovement() {
        UUID lost = aCashOutOfOneHundredWhoseAnswersAreLost();
        type("100,00", " Achat ");

        model.takeOut();

        assertThat(drawer.moves.get(2).requestId()).isEqualTo(lost);
    }

    @Test
    void aRecordedMovementTypedAgainIsANewRequest() {
        type("100", "Achat");
        model.takeOut();
        type("100", "Achat");

        model.takeOut();

        assertThat(drawer.moves).hasSize(2);
        assertThat(drawer.moves.get(1).requestId()).isNotEqualTo(drawer.moves.get(0).requestId());
    }

    @Test
    void aSecondClickWhileAMovementIsOnItsWaySendsNothingMore() {
        CashViewModel slow = model(waiting::add);
        slow.amountProperty().set("100");
        slow.reasonProperty().set("Achat");

        slow.takeOut();
        assertThat(slow.busyProperty().get()).isTrue();
        slow.takeOut();
        slow.putIn();
        slow.close();
        waiting.forEach(Runnable::run);

        assertThat(drawer.moves).hasSize(1);
        assertThat(drawer.closings).isEmpty();
        assertThat(slow.busyProperty().get()).isFalse();
    }

    @Test
    void closingSendsTheCountedCashAndHandsTheReportOfTheServer() {
        model.countedProperty().set("5 900");

        model.close();

        assertThat(drawer.closings).containsExactly(new BigDecimal("5900"));
        assertThat(closed).singleElement().satisfies(report -> {
            assertThat(report.isClosed()).isTrue();
            assertThat(report.countedCash()).isEqualByComparingTo("5900");
            assertThat(report.difference()).isEqualByComparingTo("-100");
        });
        assertThat(model.countedProperty().get()).isEmpty();
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void aCountThatIsNotAnAmountOrIsMissingIsNotSentButAnEmptyDrawerIsZero() {
        model.countedProperty().set("");
        model.close();
        model.countedProperty().set("vide");
        model.close();
        assertThat(drawer.closings).isEmpty();
        assertThat(model.messageProperty().get()).startsWith("Montant invalide.");

        model.countedProperty().set("0");
        model.close();

        assertThat(drawer.closings).containsExactly(BigDecimal.ZERO);
    }

    @Test
    void theRegisterIsNotClosedWhileASaleIsInProgress() {
        model.whileASaleIsInProgress(() -> true);
        model.countedProperty().set("5000");

        model.close();

        assertThat(drawer.closings).isEmpty();
        assertThat(closed).isEmpty();
        assertThat(model.messageProperty().get())
                .isEqualTo("Terminez ou abandonnez la vente en cours avant de clôturer la caisse.");
    }

    @Test
    void aRefusedClosingShowsTheSentenceOfTheServerAndTheRegisterStaysOpen() {
        drawer.refusal = "Vous n'avez pas les droits pour cette action.";
        model.countedProperty().set("5000");

        model.close();

        assertThat(closed).isEmpty();
        assertThat(model.messageProperty().get()).isEqualTo("Vous n'avez pas les droits pour cette action.");
        assertThat(model.countedProperty().get()).isEqualTo("5000");
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void aClosingWhoseAnswerWasLostIsRecognisedAsDoneInsteadOfBeingRefused() {
        drawer.lostAnswers = 1;
        drawer.closedBehindTheLostAnswer = true;
        model.countedProperty().set("5900");

        model.close();

        assertThat(closed).singleElement().satisfies(report -> assertThat(report.isClosed()).isTrue());
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void aClosingThatCannotReachTheServerIsSaidAndCanBeTriedAgain() {
        drawer.lostAnswers = 1;
        drawer.unreachable = true;
        model.countedProperty().set("5900");

        model.close();

        assertThat(closed).isEmpty();
        assertThat(model.messageProperty().get()).isEqualTo(UNREACHABLE);
        assertThat(model.busyProperty().get()).isFalse();
        drawer.unreachable = false;
        model.close();
        assertThat(closed).hasSize(1);
    }

    @Test
    void theSentencesOfAnEarlierActionDisappearAsSoonAsANewOneStarts() {
        CashViewModel slow = model(waiting::add);
        slow.takeOut();
        assertThat(slow.messageProperty().get()).isNotEmpty();
        slow.amountProperty().set("100");
        slow.reasonProperty().set("Achat");

        slow.takeOut();
        assertThat(slow.messageProperty().get()).isEmpty();
        waiting.forEach(Runnable::run);
        waiting.clear();
        assertThat(slow.noticeProperty().get()).isNotEmpty();
        slow.countedProperty().set("100");
        slow.close();

        assertThat(slow.noticeProperty().get()).isEmpty();
    }

    @Test
    void aSecondClickWhileTheClosingIsOnItsWaySendsNothingMore() {
        CashViewModel slow = model(waiting::add);
        slow.countedProperty().set("5900");

        slow.close();
        assertThat(slow.busyProperty().get()).isTrue();
        slow.countedProperty().set("5900");
        slow.close();
        waiting.forEach(Runnable::run);

        assertThat(drawer.closings).hasSize(1);
        assertThat(closed).hasSize(1);
    }

    private UUID aCashOutOfOneHundredWhoseAnswersAreLost() {
        drawer.lostAnswers = 2;
        type("100", "Achat");
        model.takeOut();
        assertThat(model.messageProperty().get()).isEqualTo(UNREACHABLE);
        assertThat(drawer.moves).hasSize(2);
        return drawer.moves.get(0).requestId();
    }

    private void type(String amount, String reason) {
        model.amountProperty().set(amount);
        model.reasonProperty().set(reason);
    }

    @Test
    void aRefusalRepeatedIsAnnouncedAgainSoThatTheScreenShowsItAgain() {
        List<String> said = new ArrayList<>();
        model.messageProperty().addListener((property, before, now) -> {
            if (!now.isEmpty()) {
                said.add(now);
            }
        });

        model.putIn();
        model.putIn();
        model.amountProperty().set("100");
        model.takeOut();
        model.takeOut();
        model.close();
        model.close();
        model.whileASaleIsInProgress(() -> true);
        model.close();
        model.close();

        assertThat(said).hasSize(8);
        assertThat(said.subList(0, 2)).allMatch(text -> text.startsWith("Montant invalide."));
        assertThat(said.subList(2, 4)).containsOnly("Indiquez le motif du mouvement d'espèces.");
        assertThat(said.subList(4, 6)).allMatch(text -> text.startsWith("Montant invalide."));
        assertThat(said.subList(6, 8)).allMatch(text -> text.startsWith("Terminez ou abandonnez la vente"));
    }

    private CashViewModel model(java.util.concurrent.Executor background) {
        CashViewModel created = new CashViewModel(drawer, SESSION, CASH_SESSION, background, Runnable::run);
        created.whenClosed(closed::add);
        return created;
    }

    private static final class FakeDrawer extends UnusedDepotApi {

        private final List<CashMove> moves = new ArrayList<>();
        private final List<BigDecimal> closings = new ArrayList<>();
        private String refusal;
        private int lostAnswers;
        private boolean closedBehindTheLostAnswer;
        private boolean unreachable;
        private boolean isClosed;

        @Override
        public void moveCash(Session session, UUID sessionId, CashMove move) {
            assertThat(sessionId).isEqualTo(CASH_SESSION);
            moves.add(move);
            answerOrFail();
        }

        @Override
        public CashSession closeRegister(Session session, UUID sessionId, BigDecimal countedCash) {
            assertThat(sessionId).isEqualTo(CASH_SESSION);
            if (lostAnswers > 0 && closedBehindTheLostAnswer) {
                isClosed = true;
            }
            answerOrFail();
            closings.add(countedCash);
            isClosed = true;
            return report(countedCash);
        }

        @Override
        public CashSession cashSession(Session session, UUID sessionId) {
            if (unreachable) {
                throw new ApiException(UNREACHABLE);
            }
            return isClosed ? report(new BigDecimal("5900"))
                    : new CashSession(CASH_SESSION, UUID.randomUUID(), null, "OPEN", BigDecimal.TEN, null, null, null,
                            MORNING);
        }

        private void answerOrFail() {
            if (lostAnswers > 0) {
                lostAnswers--;
                throw new ApiException(UNREACHABLE);
            }
            if (refusal != null) {
                throw new ApiException(409, refusal);
            }
        }

        private static CashSession report(BigDecimal counted) {
            BigDecimal expected = new BigDecimal("6000");
            return new CashSession(CASH_SESSION, UUID.randomUUID(), null, "CLOSED", BigDecimal.TEN, expected, counted,
                    counted.subtract(expected), MORNING);
        }
    }
}
