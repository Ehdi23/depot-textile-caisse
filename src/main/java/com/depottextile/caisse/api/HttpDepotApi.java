package com.depottextile.caisse.api;

import com.depottextile.caisse.i18n.Texts;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

public class HttpDepotApi implements DepotApi {

    private static final Duration PATIENCE = Duration.ofSeconds(10);
    private static final int SUCCESS = 200;
    private static final int REDIRECTION = 300;
    private static final String WHOLE_LIST = "?size=200";
    private static final String ID = "id";
    private static final String NAME = "name";
    private static final String SALES = "/api/sales";
    private static final String CASH_SESSIONS = "/api/cash-sessions";

    private final URI server;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(PATIENCE).build();
    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule());

    private volatile Consumer<Boolean> reachability = reachable -> { };

    public HttpDepotApi(URI server) {
        this.server = server;
    }

    @Override
    public Session logInWithPin(String username, String pin) {
        return read(send(post("/api/auth/pin-login", Map.of("username", username, "pin", pin))), Session.class);
    }

    @Override
    public List<Register> registers(Session session) {
        List<Register> registers = new ArrayList<>();
        for (JsonNode store : contentOf(send(as(session, get("/api/stores" + WHOLE_LIST))))) {
            String ofStore = "/api/stores/" + store.path(ID).asText() + "/registers" + WHOLE_LIST;
            for (JsonNode register : contentOf(send(as(session, get(ofStore))))) {
                registers.add(new Register(UUID.fromString(register.path(ID).asText()),
                        register.path("code").asText(), register.path(NAME).asText(), store.path(NAME).asText(),
                        store.path("active").asBoolean() && register.path("active").asBoolean()));
            }
        }
        return registers;
    }

    @Override
    public Optional<CashSession> openSessionOf(Session session, UUID registerId) {
        try {
            String answer = send(as(session, get(CASH_SESSIONS + "/open?registerId=" + registerId)));
            return Optional.of(read(answer, CashSession.class));
        } catch (ApiException refusal) {
            if (refusal.isNotFound()) {
                return Optional.empty();
            }
            throw refusal;
        }
    }

    @Override
    public CashSession openRegister(Session session, UUID registerId, BigDecimal openingFloat) {
        Map<String, Object> body = Map.of("registerId", registerId.toString(), "openingFloat", openingFloat);
        return read(send(as(session, post(CASH_SESSIONS, body))), CashSession.class);
    }

    @Override
    public CashSession cashSession(Session session, UUID sessionId) {
        return read(send(as(session, get(CASH_SESSIONS + "/" + sessionId))), CashSession.class);
    }

    @Override
    public void moveCash(Session session, UUID sessionId, CashMove move) {
        Map<String, Object> body = Map.of("requestId", move.requestId().toString(),
                "type", move.takenOut() ? "CASH_OUT" : "CASH_IN", "amount", move.amount(), "reason", move.reason());
        send(as(session, post(CASH_SESSIONS + "/" + sessionId + "/movements", body)));
    }

    @Override
    public CashSession closeRegister(Session session, UUID sessionId, BigDecimal countedCash) {
        String closing = CASH_SESSIONS + "/" + sessionId + "/closing";
        return read(send(as(session, post(closing, Map.of("countedCash", countedCash)))), CashSession.class);
    }

    @Override
    public Sale startSale(Session session, UUID registerId) {
        return read(send(as(session, post(SALES, Map.of("registerId", registerId.toString())))), Sale.class);
    }

    @Override
    public Sale sale(Session session, UUID saleId) {
        return read(send(as(session, get(SALES + "/" + saleId))), Sale.class);
    }

    public void whenReachabilityIsKnown(Consumer<Boolean> listener) {
        reachability = listener;
    }

    @Override
    public Article article(Session session, String code) {
        return read(send(as(session, get("/api/variants/by-barcode/" + asPathSegment(code)))), Article.class);
    }

    @Override
    public Sale scan(Session session, UUID saleId, Scan scan) {
        String lines = SALES + "/" + saleId + "/lines";
        Map<String, String> body = Map.of("requestId", scan.requestId().toString(), "scan", scan.code());
        return read(send(as(session, post(lines, body))), Sale.class);
    }

    @Override
    public Sale changeQuantity(Session session, SaleLineRef line, int quantity) {
        HttpRequest.Builder request = request(pathOf(line))
                .PUT(body(Map.of("quantity", quantity)));
        return read(send(as(session, request)), Sale.class);
    }

    @Override
    public Sale removeLine(Session session, SaleLineRef line) {
        return read(send(as(session, request(pathOf(line)).DELETE())), Sale.class);
    }

    @Override
    public Sale pay(Session session, UUID saleId, Payment payment) {
        Map<String, Object> amounts = Map.of("cashReceived", payment.cashReceived(), "cardAmount",
                payment.cardAmount());
        return read(send(as(session, post(SALES + "/" + saleId + "/payment", amounts))), Sale.class);
    }

    @Override
    public Sale abandon(Session session, UUID saleId) {
        return read(send(as(session, request(SALES + "/" + saleId).DELETE())), Sale.class);
    }

    @Override
    public Sale hold(Session session, UUID saleId, String label) {
        Map<String, String> body = label == null ? Map.of() : Map.of("label", label);
        return read(send(as(session, post(SALES + "/" + saleId + "/hold", body))), Sale.class);
    }

    @Override
    public Sale resume(Session session, UUID saleId, UUID registerId) {
        Map<String, String> body = Map.of("registerId", registerId.toString());
        return read(send(as(session, post(SALES + "/" + saleId + "/resume", body))), Sale.class);
    }

    @Override
    public List<HeldSale> heldSales(Session session, CashSession till) {
        String ofRegister = SALES + "/held" + WHOLE_LIST + "&storeId=" + till.storeId() + "&registerId="
                + till.registerId();
        return read(send(as(session, get(ofRegister))), HeldSales.class).content();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record HeldSales(List<HeldSale> content) {
    }

    private static String asPathSegment(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String pathOf(SaleLineRef line) {
        return SALES + "/" + line.saleId() + "/lines/" + line.lineId();
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(server + path)).timeout(PATIENCE)
                .header("Content-Type", "application/json");
    }

    private HttpRequest.BodyPublisher body(Map<String, ?> content) {
        try {
            return HttpRequest.BodyPublishers.ofString(json.writeValueAsString(content), StandardCharsets.UTF_8);
        } catch (JsonProcessingException unwritable) {
            throw new IllegalStateException(unwritable);
        }
    }

    private HttpRequest.Builder get(String path) {
        return HttpRequest.newBuilder(URI.create(server + path)).timeout(PATIENCE).GET();
    }

    private HttpRequest.Builder post(String path, Map<String, ?> content) {
        return request(path).POST(body(content));
    }

    private static HttpRequest.Builder as(Session session, HttpRequest.Builder request) {
        return request.header("Authorization", "Bearer " + session.accessToken());
    }

    private String send(HttpRequest.Builder request) {
        try {
            HttpResponse<String> answer = http.send(request.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            reachability.accept(true);
            if (answer.statusCode() < SUCCESS || answer.statusCode() >= REDIRECTION) {
                throw new ApiException(answer.statusCode(), refusalOf(answer.body()));
            }
            return answer.body();
        } catch (IOException unreachable) {
            reachability.accept(false);
            throw new ApiException(Texts.get("error.server.unreachable"));
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new ApiException(Texts.get("error.server.unreachable"));
        }
    }

    private <T> T read(String body, Class<T> type) {
        try {
            return json.readValue(body, type);
        } catch (JsonProcessingException unreadable) {
            throw new ApiException(Texts.get("error.server.unexpected"));
        }
    }

    private JsonNode contentOf(String page) {
        try {
            return json.readTree(page).path("content");
        } catch (JsonProcessingException unreadable) {
            throw new ApiException(Texts.get("error.server.unexpected"));
        }
    }

    /** The server answers a refusal with a French sentence in "detail": it is shown as it is. */
    private String refusalOf(String body) {
        try {
            JsonNode detail = json.readTree(body).path("detail");
            return detail.isTextual() ? detail.asText() : Texts.get("error.server.unexpected");
        } catch (JsonProcessingException notAProblem) {
            return Texts.get("error.server.unexpected");
        }
    }
}
