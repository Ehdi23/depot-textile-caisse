package com.depottextile.caisse.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HttpDepotApiTest {

    private static final String PIN = "4821";

    private static final Session SESSION = new Session("jeton-secret", null, null);
    private static final String STORE = "10000000-0000-0000-0000-000000000001";
    private static final UUID REGISTER = UUID.fromString("20000000-0000-0000-0000-000000000001");

    private final List<String> received = new ArrayList<>();
    private final List<String> authorizations = new ArrayList<>();
    private final Map<String, String> answers = new HashMap<>();
    private final Map<String, Integer> statuses = new HashMap<>();
    private HttpServer server;
    private int status;
    private String answer;

    @BeforeEach
    void startAServerThatAnswersWhatTheTestDecides() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().toString();
            remember(exchange, path);
            byte[] body = answers.getOrDefault(path, answer).getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(statuses.getOrDefault(path, status), body.length == 0 ? -1 : body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    private void remember(HttpExchange exchange, String path) throws IOException {
        received.add(exchange.getRequestMethod() + " " + path + " "
                + exchange.getRequestHeaders().getFirst("Content-Type") + " "
                + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        authorizations.add(String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")));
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

        assertThat(authorizations).containsExactly("null");
        assertThat(received).singleElement().asString()
                .startsWith("POST /api/auth/pin-login application/json ")
                .contains("\"username\":\"amina\"").contains("\"pin\":\"4821\"");
        assertThat(session.accessToken()).isEqualTo("jeton-abc");
        assertThat(session.expiresAt()).hasToString("2026-12-13T20:00:00Z");
        assertThat(session.user().displayName()).isEqualTo("Amina B.");
        assertThat(session.user().role()).isEqualTo("CASHIER");
        assertThat(session.user().username()).isEqualTo("amina");
        assertThat(session.user().id()).hasToString("00000000-0000-0000-0000-0000000000aa");
        assertThat(session.toString()).doesNotContain("jeton-abc").contains("Amina B.");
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
    void anAnswerThatIsNeitherASuccessNorARefusalOfTheServerIsNotTakenForASuccess() {
        status = 300;
        answer = "{\"accessToken\": \"jeton-abc\"}";

        assertThatThrownBy(() -> api().logInWithPin("amina", PIN)).isInstanceOf(ApiException.class)
                .hasMessage("Le serveur a répondu de façon inattendue. Réessayez.");
    }

    @Test
    void aCallInterruptedWhileWaitingIsSaidAsAnUnreachableServerAndKeepsTheInterruption() {
        status = 200;
        answer = "{}";
        Thread.currentThread().interrupt();

        assertThatThrownBy(() -> api().logInWithPin("amina", PIN)).isInstanceOf(ApiException.class)
                .hasMessageStartingWith("Le serveur de la boutique ne répond pas.");
        assertThat(Thread.interrupted()).isTrue();
    }

    @Test
    void aServerThatDoesNotAnswerIsSaidInFrench() {
        URI nowhere = URI.create("http://localhost:" + server.getAddress().getPort());
        server.stop(0);

        assertThatThrownBy(() -> new HttpDepotApi(nowhere).logInWithPin("amina", PIN))
                .isInstanceOf(ApiException.class)
                .hasMessageStartingWith("Le serveur de la boutique ne répond pas.")
                .hasMessageNotContaining(PIN)
                .satisfies(refusal -> assertThat(((ApiException) refusal).isNoAnswer()).isTrue());
    }

    @Test
    void theRegistersOfEveryStoreAreListedWithTheNameOfTheirStoreAndTheToken() {
        status = 200;
        answers.put("/api/stores?size=200", """
                {"content": [{"id": "%s", "code": "ALG1", "name": "Alger Centre", "active": true},
                             {"id": "10000000-0000-0000-0000-000000000002", "name": "Oran", "active": false}],
                 "page": {"totalElements": 2}}
                """.formatted(STORE));
        answers.put("/api/stores/" + STORE + "/registers?size=200", """
                {"content": [{"id": "%s", "storeId": "%s", "code": "C1", "name": "Caisse 1", "active": true},
                             {"id": "20000000-0000-0000-0000-000000000002", "code": "C2", "name": "Caisse 2",
                              "active": false}]}
                """.formatted(REGISTER, STORE));
        answers.put("/api/stores/10000000-0000-0000-0000-000000000002/registers?size=200", """
                {"content": [{"id": "20000000-0000-0000-0000-000000000003", "code": "C1", "name": "Caisse Oran",
                              "active": true}]}
                """);

        List<Register> registers = api().registers(SESSION);

        assertThat(registers).containsExactly(
                new Register(REGISTER, "C1", "Caisse 1", "Alger Centre", true),
                new Register(UUID.fromString("20000000-0000-0000-0000-000000000002"), "C2", "Caisse 2",
                        "Alger Centre", false),
                new Register(UUID.fromString("20000000-0000-0000-0000-000000000003"), "C1", "Caisse Oran", "Oran",
                        false));
        assertThat(authorizations).hasSize(3).containsOnly("Bearer jeton-secret");
        assertThat(received).allMatch(call -> call.startsWith("GET "));
    }

    @Test
    void aRegisterWithoutOpenSessionIsNotAnErrorButAnyOtherRefusalIs() {
        status = 404;
        answer = "{\"status\": 404, \"detail\": \"Aucune session n'est ouverte sur cette caisse.\"}";
        assertThat(api().openSessionOf(SESSION, REGISTER)).isEmpty();
        assertThat(received).last().asString().startsWith("GET /api/cash-sessions/open?registerId=" + REGISTER);
        assertThat(authorizations).last().isEqualTo("Bearer jeton-secret");

        status = 403;
        answer = "{\"status\": 403, \"detail\": \"Vous n'avez pas les droits pour cette action.\"}";
        assertThatThrownBy(() -> api().openSessionOf(SESSION, REGISTER)).isInstanceOf(ApiException.class)
                .hasMessage("Vous n'avez pas les droits pour cette action.")
                .hasMessageNotContaining("jeton-secret");
    }

    @Test
    void theOpenSessionOfARegisterIsRead() {
        status = 200;
        answer = """
                {"id": "30000000-0000-0000-0000-000000000001", "registerId": "%s", "status": "OPEN",
                 "openingFloat": 5000.50, "expectedCash": 7000.00, "openedAt": "2026-12-13T08:00:00Z"}
                """.formatted(REGISTER);

        CashSession session = api().openSessionOf(SESSION, REGISTER).orElseThrow();

        assertThat(session.id()).hasToString("30000000-0000-0000-0000-000000000001");
        assertThat(session.registerId()).isEqualTo(REGISTER);
        assertThat(session.openingFloat()).isEqualByComparingTo("5000.50");
        assertThat(session.openedAt()).hasToString("2026-12-13T08:00:00Z");
    }

    @Test
    void openingARegisterSendsItsFloatAndReadsTheSession() {
        status = 201;
        answer = "{\"id\": \"30000000-0000-0000-0000-000000000001\", \"registerId\": \"%s\", "
                .formatted(REGISTER) + "\"openingFloat\": 5000.50, \"openedAt\": \"2026-12-13T08:00:00Z\"}";

        CashSession session = api().openRegister(SESSION, REGISTER, new BigDecimal("5000.50"));

        assertThat(received).singleElement().asString()
                .startsWith("POST /api/cash-sessions application/json ")
                .contains("\"registerId\":\"" + REGISTER + "\"").contains("\"openingFloat\":5000.50");
        assertThat(authorizations).containsExactly("Bearer jeton-secret");
        assertThat(session.openingFloat()).isEqualByComparingTo("5000.50");

        status = 409;
        answer = "{\"status\": 409, \"detail\": \"Une session est déjà ouverte sur cette caisse.\"}";
        assertThatThrownBy(() -> api().openRegister(SESSION, REGISTER, BigDecimal.TEN))
                .isInstanceOf(ApiException.class).hasMessage("Une session est déjà ouverte sur cette caisse.")
                .satisfies(refusal -> assertThat(((ApiException) refusal).isNotFound()).isFalse());
    }

    @Test
    void everyStepOfASaleCallsItsAddressWithTheTokenAndReadsTheBasket() {
        UUID sale = UUID.fromString("40000000-0000-0000-0000-000000000001");
        UUID line = UUID.fromString("50000000-0000-0000-0000-000000000001");
        SaleLineRef ref = new SaleLineRef(sale, line);
        status = 200;
        answer = """
                {"id": "%s", "number": "V-00000007", "status": "OPEN", "total": 3000.00, "changeGiven": 500.00,
                 "lines": [{"id": "%s", "productName": "T-shirt coton", "size": "M", "colour": "Noir",
                            "unitPrice": 1500.00, "quantity": 2, "lineTotal": 3000.00, "insufficientStock": true,
                            "sku": "TS-M"}]}
                """.formatted(sale, line);

        Sale started = api().startSale(SESSION, REGISTER);
        List<Sale> answers = List.of(started, api().sale(SESSION, sale),
                api().scan(SESSION, sale, new Scan(line, "6130000000017")),
                api().changeQuantity(SESSION, ref, 3), api().removeLine(SESSION, ref),
                api().pay(SESSION, sale, new Payment(new BigDecimal("2000"), new BigDecimal("1000.50"))),
                api().abandon(SESSION, sale));

        assertThat(received).hasSize(7);
        assertThat(received.get(0)).startsWith("POST /api/sales application/json ")
                .contains("\"registerId\":\"" + REGISTER + "\"");
        assertThat(received.get(1)).startsWith("GET /api/sales/" + sale + " ");
        assertThat(received.get(2)).startsWith("POST /api/sales/" + sale + "/lines application/json ")
                .contains("\"scan\":\"6130000000017\"").contains("\"requestId\":\"" + line + "\"");
        assertThat(received.get(3)).startsWith("PUT /api/sales/" + sale + "/lines/" + line + " application/json ")
                .contains("\"quantity\":3");
        assertThat(received.get(4)).startsWith("DELETE /api/sales/" + sale + "/lines/" + line + " ");
        assertThat(received.get(5)).startsWith("POST /api/sales/" + sale + "/payment application/json ")
                .contains("\"cashReceived\":2000").contains("\"cardAmount\":1000.50");
        assertThat(received.get(6)).startsWith("DELETE /api/sales/" + sale + " ");
        assertThat(authorizations).hasSize(7).containsOnly("Bearer jeton-secret");
        assertThat(answers).hasSize(7).allSatisfy(each -> assertThat(each).isEqualTo(started));
        assertThat(started.id()).isEqualTo(sale);
        assertThat(started.number()).isEqualTo("V-00000007");
        assertThat(started.status()).isEqualTo("OPEN");
        assertThat(started.total()).isEqualByComparingTo("3000.00");
        assertThat(started.changeGiven()).isEqualByComparingTo("500.00");
        assertThat(started.lines()).containsExactly(new SaleLine(line, "T-shirt coton", "M", "Noir",
                new BigDecimal("1500.00"), 2, new BigDecimal("3000.00"), true));
    }

    @Test
    void aSaleWithoutLinesIsAnEmptyBasketAndARefusedStepIsTheSentenceOfTheServer() {
        UUID sale = UUID.randomUUID();
        status = 201;
        answer = "{\"id\": \"%s\", \"status\": \"OPEN\", \"total\": 0}".formatted(sale);
        assertThat(api().startSale(SESSION, REGISTER).lines()).isEmpty();

        status = 409;
        answer = "{\"detail\": \"Stock insuffisant : 0 disponible(s) dans cette boutique.\"}";
        assertThatThrownBy(() -> api().scan(SESSION, sale, new Scan(sale, "6130000000017")))
                .isInstanceOf(ApiException.class)
                .hasMessage("Stock insuffisant : 0 disponible(s) dans cette boutique.")
                .satisfies(refusal -> assertThat(((ApiException) refusal).isNoAnswer()).isFalse());
    }

    @Test
    void anUnreadableListIsSaidWithoutItsContent() {
        status = 200;
        answer = "pas du json";

        assertThatThrownBy(() -> api().registers(SESSION)).isInstanceOf(ApiException.class)
                .hasMessage("Le serveur a répondu de façon inattendue. Réessayez.");
    }

    @Test
    void theRegistersOfEveryStoreAreListedWithTheNameOfTheirStoreAndTheToken() {
        status = 200;
        answers.put("/api/stores?size=200", """
                {"content": [{"id": "%s", "code": "ALG1", "name": "Alger Centre", "active": true},
                             {"id": "10000000-0000-0000-0000-000000000002", "name": "Oran", "active": false}],
                 "page": {"totalElements": 2}}
                """.formatted(STORE));
        answers.put("/api/stores/" + STORE + "/registers?size=200", """
                {"content": [{"id": "%s", "storeId": "%s", "code": "C1", "name": "Caisse 1", "active": true},
                             {"id": "20000000-0000-0000-0000-000000000002", "code": "C2", "name": "Caisse 2",
                              "active": false}]}
                """.formatted(REGISTER, STORE));
        answers.put("/api/stores/10000000-0000-0000-0000-000000000002/registers?size=200", """
                {"content": [{"id": "20000000-0000-0000-0000-000000000003", "code": "C1", "name": "Caisse Oran",
                              "active": true}]}
                """);

        List<Register> registers = api().registers(SESSION);

        assertThat(registers).containsExactly(
                new Register(REGISTER, "C1", "Caisse 1", "Alger Centre", true),
                new Register(UUID.fromString("20000000-0000-0000-0000-000000000002"), "C2", "Caisse 2",
                        "Alger Centre", false),
                new Register(UUID.fromString("20000000-0000-0000-0000-000000000003"), "C1", "Caisse Oran", "Oran",
                        false));
        assertThat(authorizations).hasSize(3).containsOnly("Bearer jeton-secret");
        assertThat(received).allMatch(call -> call.startsWith("GET "));
    }

    @Test
    void aRegisterWithoutOpenSessionIsNotAnErrorButAnyOtherRefusalIs() {
        status = 404;
        answer = "{\"status\": 404, \"detail\": \"Aucune session n'est ouverte sur cette caisse.\"}";
        assertThat(api().openSessionOf(SESSION, REGISTER)).isEmpty();
        assertThat(received).last().asString().startsWith("GET /api/cash-sessions/open?registerId=" + REGISTER);
        assertThat(authorizations).last().isEqualTo("Bearer jeton-secret");

        status = 403;
        answer = "{\"status\": 403, \"detail\": \"Vous n'avez pas les droits pour cette action.\"}";
        assertThatThrownBy(() -> api().openSessionOf(SESSION, REGISTER)).isInstanceOf(ApiException.class)
                .hasMessage("Vous n'avez pas les droits pour cette action.")
                .hasMessageNotContaining("jeton-secret");
    }

    @Test
    void theOpenSessionOfARegisterIsRead() {
        status = 200;
        answer = """
                {"id": "30000000-0000-0000-0000-000000000001", "registerId": "%s", "status": "OPEN",
                 "openingFloat": 5000.50, "expectedCash": 7000.00, "openedAt": "2026-12-13T08:00:00Z"}
                """.formatted(REGISTER);

        CashSession session = api().openSessionOf(SESSION, REGISTER).orElseThrow();

        assertThat(session.id()).hasToString("30000000-0000-0000-0000-000000000001");
        assertThat(session.registerId()).isEqualTo(REGISTER);
        assertThat(session.openingFloat()).isEqualByComparingTo("5000.50");
        assertThat(session.openedAt()).hasToString("2026-12-13T08:00:00Z");
    }

    @Test
    void openingARegisterSendsItsFloatAndReadsTheSession() {
        status = 201;
        answer = "{\"id\": \"30000000-0000-0000-0000-000000000001\", \"registerId\": \"%s\", "
                .formatted(REGISTER) + "\"openingFloat\": 5000.50, \"openedAt\": \"2026-12-13T08:00:00Z\"}";

        CashSession session = api().openRegister(SESSION, REGISTER, new BigDecimal("5000.50"));

        assertThat(received).singleElement().asString()
                .startsWith("POST /api/cash-sessions application/json ")
                .contains("\"registerId\":\"" + REGISTER + "\"").contains("\"openingFloat\":5000.50");
        assertThat(authorizations).containsExactly("Bearer jeton-secret");
        assertThat(session.openingFloat()).isEqualByComparingTo("5000.50");

        status = 409;
        answer = "{\"status\": 409, \"detail\": \"Une session est déjà ouverte sur cette caisse.\"}";
        assertThatThrownBy(() -> api().openRegister(SESSION, REGISTER, BigDecimal.TEN))
                .isInstanceOf(ApiException.class).hasMessage("Une session est déjà ouverte sur cette caisse.")
                .satisfies(refusal -> assertThat(((ApiException) refusal).isNotFound()).isFalse());
    }

    @Test
    void everyStepOfASaleCallsItsAddressWithTheTokenAndReadsTheBasket() {
        UUID sale = UUID.fromString("40000000-0000-0000-0000-000000000001");
        UUID line = UUID.fromString("50000000-0000-0000-0000-000000000001");
        SaleLineRef ref = new SaleLineRef(sale, line);
        status = 200;
        answer = """
                {"id": "%s", "number": "V-00000007", "status": "OPEN", "total": 3000.00, "changeGiven": 500.00,
                 "lines": [{"id": "%s", "productName": "T-shirt coton", "size": "M", "colour": "Noir",
                            "unitPrice": 1500.00, "quantity": 2, "lineTotal": 3000.00, "insufficientStock": true,
                            "sku": "TS-M"}]}
                """.formatted(sale, line);

        Sale started = api().startSale(SESSION, REGISTER);
        List<Sale> answers = List.of(started, api().sale(SESSION, sale), api().scan(SESSION, sale, "6130000000017"),
                api().changeQuantity(SESSION, ref, 3), api().removeLine(SESSION, ref),
                api().pay(SESSION, sale, new Payment(new BigDecimal("2000"), new BigDecimal("1000.50"))),
                api().abandon(SESSION, sale));

        assertThat(received).hasSize(7);
        assertThat(received.get(0)).startsWith("POST /api/sales application/json ")
                .contains("\"registerId\":\"" + REGISTER + "\"");
        assertThat(received.get(1)).startsWith("GET /api/sales/" + sale + " ");
        assertThat(received.get(2)).startsWith("POST /api/sales/" + sale + "/lines application/json ")
                .contains("\"scan\":\"6130000000017\"");
        assertThat(received.get(3)).startsWith("PUT /api/sales/" + sale + "/lines/" + line + " application/json ")
                .contains("\"quantity\":3");
        assertThat(received.get(4)).startsWith("DELETE /api/sales/" + sale + "/lines/" + line + " ");
        assertThat(received.get(5)).startsWith("POST /api/sales/" + sale + "/payment application/json ")
                .contains("\"cashReceived\":2000").contains("\"cardAmount\":1000.50");
        assertThat(received.get(6)).startsWith("DELETE /api/sales/" + sale + " ");
        assertThat(authorizations).hasSize(7).containsOnly("Bearer jeton-secret");
        assertThat(answers).hasSize(7).allSatisfy(each -> assertThat(each).isEqualTo(started));
        assertThat(started.id()).isEqualTo(sale);
        assertThat(started.number()).isEqualTo("V-00000007");
        assertThat(started.status()).isEqualTo("OPEN");
        assertThat(started.total()).isEqualByComparingTo("3000.00");
        assertThat(started.changeGiven()).isEqualByComparingTo("500.00");
        assertThat(started.lines()).containsExactly(new SaleLine(line, "T-shirt coton", "M", "Noir",
                new BigDecimal("1500.00"), 2, new BigDecimal("3000.00"), true));
    }

    @Test
    void aSaleWithoutLinesIsAnEmptyBasketAndARefusedStepIsTheSentenceOfTheServer() {
        UUID sale = UUID.randomUUID();
        status = 201;
        answer = "{\"id\": \"%s\", \"status\": \"OPEN\", \"total\": 0}".formatted(sale);
        assertThat(api().startSale(SESSION, REGISTER).lines()).isEmpty();

        status = 409;
        answer = "{\"detail\": \"Stock insuffisant : 0 disponible(s) dans cette boutique.\"}";
        assertThatThrownBy(() -> api().scan(SESSION, sale, "6130000000017")).isInstanceOf(ApiException.class)
                .hasMessage("Stock insuffisant : 0 disponible(s) dans cette boutique.");
    }

    @Test
    void anUnreadableListIsSaidWithoutItsContent() {
        status = 200;
        answer = "pas du json";

        assertThatThrownBy(() -> api().registers(SESSION)).isInstanceOf(ApiException.class)
                .hasMessage("Le serveur a répondu de façon inattendue. Réessayez.");
    }

    private HttpDepotApi api() {
        return new HttpDepotApi(URI.create("http://localhost:" + server.getAddress().getPort()));
    }
}
