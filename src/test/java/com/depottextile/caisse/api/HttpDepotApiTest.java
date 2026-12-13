package com.depottextile.caisse.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HttpDepotApiTest {

    private static final String PIN = "4821";

    private final List<String> received = new ArrayList<>();
    private HttpServer server;
    private int status;
    private String answer;

    @BeforeEach
    void startAServerThatAnswersWhatTheTestDecides() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            received.add(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " "
                    + exchange.getRequestHeaders().getFirst("Content-Type") + " "
                    + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = answer.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopTheServer() {
        server.stop(0);
    }

    @Test
    void aPinLoginSendsTheUsernameAndThePinAndReadsTheSession() {
        status = 200;
        answer = """
                {"accessToken": "jeton-abc", "tokenType": "Bearer", "expiresAt": "2026-12-13T20:00:00Z",
                 "user": {"id": "00000000-0000-0000-0000-0000000000aa", "username": "amina",
                          "displayName": "Amina B.", "role": "CASHIER", "active": true}}
                """;

        Session session = api().logInWithPin("amina", PIN);

        assertThat(received).singleElement().asString()
                .startsWith("POST /api/auth/pin-login application/json ")
                .contains("\"username\":\"amina\"").contains("\"pin\":\"4821\"");
        assertThat(session.accessToken()).isEqualTo("jeton-abc");
        assertThat(session.expiresAt()).hasToString("2026-12-13T20:00:00Z");
        assertThat(session.user().displayName()).isEqualTo("Amina B.");
        assertThat(session.user().role()).isEqualTo("CASHIER");
        assertThat(session.user().username()).isEqualTo("amina");
        assertThat(session.user().id()).hasToString("00000000-0000-0000-0000-0000000000aa");
        assertThat(session.toString()).doesNotContain("jeton-abc");
    }

    @Test
    void aRefusalIsTheFrenchSentenceOfTheServerWithoutThePin() {
        status = 401;
        answer = "{\"title\": \"Unauthorized\", \"status\": 401, "
                + "\"detail\": \"Identifiant ou mot de passe incorrect.\"}";

        assertThatThrownBy(() -> api().logInWithPin("amina", PIN))
                .isInstanceOf(ApiException.class)
                .hasMessage("Identifiant ou mot de passe incorrect.")
                .hasMessageNotContaining(PIN);
    }

    @Test
    void anAnswerThatIsNotARefusalOfTheServerIsSaidWithoutItsContent() {
        String expected = "Le serveur a répondu de façon inattendue. Réessayez.";
        status = 502;
        answer = "<html>Bad Gateway 4821</html>";
        assertThatThrownBy(() -> api().logInWithPin("amina", PIN)).isInstanceOf(ApiException.class)
                .hasMessage(expected);

        status = 500;
        answer = "{\"status\": 500}";
        assertThatThrownBy(() -> api().logInWithPin("amina", PIN)).hasMessage(expected);

        status = 200;
        answer = "pas du json";
        assertThatThrownBy(() -> api().logInWithPin("amina", PIN)).isInstanceOf(ApiException.class)
                .hasMessage(expected);
    }

    @Test
    void aServerThatDoesNotAnswerIsSaidInFrench() {
        URI nowhere = URI.create("http://localhost:" + server.getAddress().getPort());
        server.stop(0);

        assertThatThrownBy(() -> new HttpDepotApi(nowhere).logInWithPin("amina", PIN))
                .isInstanceOf(ApiException.class)
                .hasMessageStartingWith("Le serveur de la boutique ne répond pas.")
                .hasMessageNotContaining(PIN);
    }

    private HttpDepotApi api() {
        return new HttpDepotApi(URI.create("http://localhost:" + server.getAddress().getPort()));
    }
}
