package com.depottextile.caisse.login;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.Cashier;
import com.depottextile.caisse.api.DepotApi;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.UnusedDepotApi;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LoginViewModelTest {

    private static final Session SESSION = new Session("jeton", Instant.parse("2026-12-13T20:00:00Z"),
            new Cashier(UUID.randomUUID(), "amina", "Amina", "CASHIER"));

    private final List<String> attempts = new ArrayList<>();
    private final List<Runnable> waiting = new ArrayList<>();
    private final List<Session> loggedIn = new ArrayList<>();
    private String refusal;

    @Test
    void aRightPinOpensTheSessionAndLeavesNoPinOnTheScreen() {
        LoginViewModel model = model();
        model.usernameProperty().set("  amina ");
        model.pinProperty().set("4821");

        model.logIn();

        assertThat(attempts).containsExactly("amina/4821");
        assertThat(loggedIn).containsExactly(SESSION);
        assertThat(model.pinProperty().get()).isEmpty();
        assertThat(model.messageProperty().get()).isEmpty();
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void aRefusalShowsTheSentenceOfTheServerAndOpensNothing() {
        refusal = "Identifiant ou mot de passe incorrect.";
        LoginViewModel model = model();
        model.usernameProperty().set("amina");
        model.pinProperty().set("0000");

        model.logIn();

        assertThat(loggedIn).isEmpty();
        assertThat(model.messageProperty().get()).isEqualTo("Identifiant ou mot de passe incorrect.");
        assertThat(model.pinProperty().get()).isEmpty();
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void withoutAUsernameOrAPinTheServerIsNotCalled() {
        LoginViewModel model = model();
        model.pinProperty().set("4821");
        model.logIn();
        model.usernameProperty().set("amina");
        model.pinProperty().set("   ");
        model.logIn();

        assertThat(attempts).isEmpty();
        assertThat(loggedIn).isEmpty();
        assertThat(model.messageProperty().get()).isEqualTo("Saisissez votre identifiant et votre code PIN.");
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(model.pinProperty().get()).isEmpty();
    }

    @Test
    void aSecondClickWhileTheFirstAttemptIsOnItsWaySendsNothingMore() {
        LoginViewModel model = new LoginViewModel(api(), waiting::add, Runnable::run, loggedIn::add);
        model.usernameProperty().set("amina");
        model.pinProperty().set("4821");

        model.logIn();
        assertThat(model.busyProperty().get()).isTrue();
        model.pinProperty().set("4821");
        model.logIn();
        waiting.forEach(Runnable::run);

        assertThat(attempts).containsExactly("amina/4821");
        assertThat(loggedIn).hasSize(1);
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void anEarlierMessageDisappearsWhenANewAttemptStarts() {
        LoginViewModel model = new LoginViewModel(api(), waiting::add, Runnable::run, loggedIn::add);
        model.logIn();
        assertThat(model.messageProperty().get()).isNotEmpty();
        model.usernameProperty().set("amina");
        model.pinProperty().set("4821");

        model.logIn();

        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void aMissingFieldRepeatedIsAnnouncedAgainSoThatTheScreenShowsItAgain() {
        LoginViewModel model = model();
        List<String> said = new ArrayList<>();
        model.messageProperty().addListener((property, before, now) -> {
            if (!now.isEmpty()) {
                said.add(now);
            }
        });

        model.logIn();
        model.logIn();

        assertThat(said).containsExactly("Saisissez votre identifiant et votre code PIN.",
                "Saisissez votre identifiant et votre code PIN.");
    }

    private LoginViewModel model() {
        return new LoginViewModel(api(), Runnable::run, Runnable::run, loggedIn::add);
    }

    private DepotApi api() {
        return new UnusedDepotApi() {
            @Override
            public Session logInWithPin(String username, String pin) {
                attempts.add(username + "/" + pin);
                if (refusal != null) {
                    throw new ApiException(refusal);
                }
                return SESSION;
            }
        };
    }
}
