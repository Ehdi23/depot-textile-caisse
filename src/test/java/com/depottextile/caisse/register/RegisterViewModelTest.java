package com.depottextile.caisse.register;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CashSession;
import com.depottextile.caisse.api.Cashier;
import com.depottextile.caisse.api.Register;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.UnusedDepotApi;
import com.depottextile.caisse.register.RegisterViewModel.State;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RegisterViewModelTest {

    private static final Instant MORNING = Instant.parse("2026-12-13T08:00:00Z");
    private static final Session SESSION = new Session("jeton", MORNING.plusSeconds(3600),
            new Cashier(UUID.randomUUID(), "amina", "Amina", "CASHIER"));
    private static final Register FIRST = new Register(UUID.randomUUID(), "C1", "Caisse 1", "Alger", true);
    private static final Register SECOND = new Register(UUID.randomUUID(), "C2", "Caisse 2", "Alger", true);
    private static final Register RETIRED = new Register(UUID.randomUUID(), "C9", "Ancienne", "Alger", false);

    private final FakeApi api = new FakeApi();
    private final List<Runnable> waiting = new ArrayList<>();

    @Test
    void theOnlyActiveRegisterIsTakenWithoutAskingAndShownClosed() {
        api.registers = List.of(FIRST, RETIRED);
        RegisterViewModel model = model();

        model.load();

        assertThat(model.getRegisters()).containsExactly(FIRST);
        assertThat(model.registerProperty().get()).isEqualTo(FIRST);
        assertThat(model.stateProperty().get()).isEqualTo(State.CLOSED);
        assertThat(model.cashSessionProperty().get()).isNull();
        assertThat(api.asked).containsExactly("registers jeton", "open-session " + FIRST.id());
    }

    @Test
    void withSeveralRegistersTheCashierChoosesAndSeesTheOneAlreadyOpen() {
        api.registers = List.of(FIRST, SECOND);
        api.open = Optional.of(cashSession(SECOND, "5000.00"));
        RegisterViewModel model = model();

        model.load();
        assertThat(model.stateProperty().get()).isEqualTo(State.CHOOSING);
        assertThat(model.registerProperty().get()).isNull();
        model.choose(SECOND);

        assertThat(model.stateProperty().get()).isEqualTo(State.OPEN);
        assertThat(model.registerProperty().get()).isEqualTo(SECOND);
        assertThat(model.cashSessionProperty().get().openingFloat()).isEqualByComparingTo("5000.00");
    }

    @Test
    void withoutAnyActiveRegisterTheScreenSaysWhatToDo() {
        api.registers = List.of(RETIRED);
        RegisterViewModel model = model();

        model.load();

        assertThat(model.stateProperty().get()).isEqualTo(State.UNAVAILABLE);
        assertThat(model.messageProperty().get()).startsWith("Aucune caisse active");
    }

    @Test
    void aServerThatRefusesOrDoesNotAnswerIsShownAndCanBeTriedAgain() {
        api.refusal = "Le serveur de la boutique ne répond pas.";
        RegisterViewModel model = model();
        model.load();
        assertThat(model.stateProperty().get()).isEqualTo(State.UNAVAILABLE);
        assertThat(model.messageProperty().get()).isEqualTo("Le serveur de la boutique ne répond pas.");

        api.refusal = null;
        api.registers = List.of(FIRST);
        model.load();

        assertThat(model.stateProperty().get()).isEqualTo(State.CLOSED);
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void openingSendsTheFloatTypedTheFrenchWayAndShowsTheRegisterOpen() {
        RegisterViewModel model = closedRegister();
        model.openingFloatProperty().set("5 000,50");

        model.openRegister();

        assertThat(api.asked).contains("open " + FIRST.id() + " 5000.50");
        assertThat(model.stateProperty().get()).isEqualTo(State.OPEN);
        assertThat(model.cashSessionProperty().get().openingFloat()).isEqualByComparingTo("5000.50");
        assertThat(model.openingFloatProperty().get()).isEmpty();
        assertThat(model.messageProperty().get()).isEmpty();
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void aFloatThatIsNotAnAmountIsNotSent() {
        RegisterViewModel model = closedRegister();
        model.openingFloatProperty().set("cinq mille");

        model.openRegister();

        assertThat(api.asked).noneMatch(call -> call.startsWith("open "));
        assertThat(model.stateProperty().get()).isEqualTo(State.CLOSED);
        assertThat(model.messageProperty().get()).startsWith("Montant invalide.");
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void aSecondClickWhileTheOpeningIsOnItsWaySendsNothingMore() {
        api.registers = List.of(FIRST);
        RegisterViewModel model = new RegisterViewModel(api, SESSION, waiting::add, Runnable::run);
        model.load();
        drain();
        model.openingFloatProperty().set("100");

        model.openRegister();
        assertThat(model.busyProperty().get()).isTrue();
        model.openRegister();
        drain();

        assertThat(api.asked).filteredOn(call -> call.startsWith("open ")).hasSize(1);
        assertThat(model.stateProperty().get()).isEqualTo(State.OPEN);
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void aRefusedOpeningShowsTheSentenceOfTheServerAndKeepsTheRegisterClosed() {
        RegisterViewModel model = closedRegister();
        api.openingRefusal = "Cette caisse ou sa boutique est désactivée.";
        model.openingFloatProperty().set("100");

        model.openRegister();

        assertThat(model.stateProperty().get()).isEqualTo(State.CLOSED);
        assertThat(model.messageProperty().get()).isEqualTo("Cette caisse ou sa boutique est désactivée.");
        assertThat(model.openingFloatProperty().get()).isEqualTo("100");
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void anOpeningRefusedBecauseTheRegisterIsAlreadyOpenShowsItOpen() {
        RegisterViewModel model = closedRegister();
        api.openingRefusal = "Une session est déjà ouverte sur cette caisse.";
        api.open = Optional.of(cashSession(FIRST, "300.00"));
        model.openingFloatProperty().set("100");

        model.openRegister();

        assertThat(model.stateProperty().get()).isEqualTo(State.OPEN);
        assertThat(model.cashSessionProperty().get().openingFloat()).isEqualByComparingTo("300.00");
        assertThat(model.messageProperty().get()).isEqualTo("Une session est déjà ouverte sur cette caisse.");
    }

    @Test
    void anOpeningRefusedWhileTheServerStopsAnsweringStaysClosedWithTheFirstSentence() {
        RegisterViewModel model = closedRegister();
        api.openingRefusal = "Cette caisse ou sa boutique est désactivée.";
        api.refusal = "Le serveur de la boutique ne répond pas.";
        model.openingFloatProperty().set("100");

        model.openRegister();

        assertThat(model.stateProperty().get()).isEqualTo(State.CLOSED);
        assertThat(model.messageProperty().get()).isEqualTo("Cette caisse ou sa boutique est désactivée.");
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void theScreenSaysItIsLoadingWhileTheServerIsAsked() {
        api.registers = List.of(FIRST, SECOND);
        RegisterViewModel slow = new RegisterViewModel(api, SESSION, waiting::add, Runnable::run);
        slow.load();
        drain();
        assertThat(slow.stateProperty().get()).isEqualTo(State.CHOOSING);

        slow.choose(FIRST);
        assertThat(slow.stateProperty().get()).isEqualTo(State.LOADING);
        drain();
        assertThat(slow.stateProperty().get()).isEqualTo(State.CLOSED);
        slow.load();

        assertThat(slow.stateProperty().get()).isEqualTo(State.LOADING);
    }

    @Test
    void theSentenceOfAnEarlierRefusalDisappearsAsSoonAsANewOpeningStarts() {
        api.registers = List.of(FIRST);
        RegisterViewModel slow = new RegisterViewModel(api, SESSION, waiting::add, Runnable::run);
        slow.load();
        drain();
        slow.openingFloatProperty().set("abc");
        slow.openRegister();
        assertThat(slow.messageProperty().get()).startsWith("Montant invalide.");
        slow.openingFloatProperty().set("100");

        slow.openRegister();

        assertThat(slow.messageProperty().get()).isEmpty();
        assertThat(slow.busyProperty().get()).isTrue();
    }

    @Test
    void theReportOfAClosingReplacesAnEarlierSentence() {
        RegisterViewModel model = closedRegister();
        api.openingRefusal = "Une session est déjà ouverte sur cette caisse.";
        api.open = Optional.of(cashSession(FIRST, "300.00"));
        model.openingFloatProperty().set("100");
        model.openRegister();
        assertThat(model.messageProperty().get()).isNotEmpty();

        model.closed(new CashSession(UUID.randomUUID(), FIRST.id(), null, "CLOSED", BigDecimal.TEN, BigDecimal.TEN,
                BigDecimal.TEN, BigDecimal.ZERO, MORNING));

        assertThat(model.messageProperty().get()).isEmpty();
        assertThat(model.noticeProperty().get()).startsWith("Caisse clôturée.");
    }

    @Test
    void aClosedRegisterShowsItsReportAndCanBeOpenedAgain() {
        RegisterViewModel model = closedRegister();
        model.openingFloatProperty().set("5000");
        model.openRegister();
        CashSession report = new CashSession(UUID.randomUUID(), FIRST.id(), null, "CLOSED", new BigDecimal("5000"),
                new BigDecimal("6000.00"), new BigDecimal("5900.00"), new BigDecimal("-100.00"), MORNING);

        model.closed(report);

        assertThat(model.stateProperty().get()).isEqualTo(State.CLOSED);
        assertThat(model.cashSessionProperty().get()).isNull();
        assertThat(model.noticeProperty().get())
                .isEqualTo("Caisse clôturée. Attendu : 6 000,00 DA. Compté : 5 900,00 DA. Écart : -100,00 DA.");
        assertThat(model.messageProperty().get()).isEmpty();
        model.openingFloatProperty().set("200");
        model.openRegister();
        assertThat(model.stateProperty().get()).isEqualTo(State.OPEN);
        assertThat(model.noticeProperty().get()).isEmpty();
    }

    @Test
    void aRefusedFloatRepeatedIsAnnouncedAgainSoThatTheScreenShowsItAgain() {
        RegisterViewModel model = closedRegister();
        List<String> said = new ArrayList<>();
        model.messageProperty().addListener((property, before, now) -> {
            if (!now.isEmpty()) {
                said.add(now);
            }
        });

        model.openingFloatProperty().set("abc");
        model.openRegister();
        model.openRegister();

        assertThat(said).hasSize(2).allMatch(text -> text.startsWith("Montant invalide."));
    }

    private RegisterViewModel closedRegister() {
        api.registers = List.of(FIRST);
        RegisterViewModel model = model();
        model.load();
        assertThat(model.stateProperty().get()).isEqualTo(State.CLOSED);
        return model;
    }

    private RegisterViewModel model() {
        return new RegisterViewModel(api, SESSION, Runnable::run, Runnable::run);
    }

    private void drain() {
        while (!waiting.isEmpty()) {
            waiting.remove(0).run();
        }
    }

    private static CashSession cashSession(Register register, String openingFloat) {
        return new CashSession(UUID.randomUUID(), register.id(), null, "OPEN", new BigDecimal(openingFloat), null,
                null, null, MORNING);
    }

    private static final class FakeApi extends UnusedDepotApi {

        private final List<String> asked = new ArrayList<>();
        private List<Register> registers = List.of();
        private Optional<CashSession> open = Optional.empty();
        private String refusal;
        private String openingRefusal;

        @Override
        public List<Register> registers(Session session) {
            asked.add("registers " + session.accessToken());
            refuseIfAsked();
            return registers;
        }

        @Override
        public Optional<CashSession> openSessionOf(Session session, UUID registerId) {
            asked.add("open-session " + registerId);
            refuseIfAsked();
            return open;
        }

        @Override
        public CashSession openRegister(Session session, UUID registerId, BigDecimal openingFloat) {
            asked.add("open " + registerId + " " + openingFloat);
            if (openingRefusal != null) {
                throw new ApiException(openingRefusal);
            }
            open = Optional.of(new CashSession(UUID.randomUUID(), registerId, null, "OPEN", openingFloat, null, null,
                    null, MORNING));
            return open.get();
        }

        private void refuseIfAsked() {
            if (refusal != null) {
                throw new ApiException(refusal);
            }
        }
    }
}
