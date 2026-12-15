package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class HttpDepotApi implements DepotApi {

    private static final String WHOLE_LIST = "?size=200";
    private static final String ID = "id";
    private static final String NAME = "name";
    private static final String SALES = "/api/sales";
    private static final String CASH_SESSIONS = "/api/cash-sessions";

    private final Wire wire;

    public HttpDepotApi(Wire wire) {
        this.wire = wire;
    }

    @Override
    public Session logInWithPin(String username, String pin) {
        Map<String, String> who = Map.of("username", username, "pin", pin);
        return wire.read(wire.postOpenly("/api/auth/pin-login", who), Session.class);
    }

    @Override
    public List<Register> registers(Session session) {
        List<Register> registers = new ArrayList<>();
        for (JsonNode store : wire.contentOf(wire.get(session, "/api/stores" + WHOLE_LIST))) {
            String ofStore = "/api/stores/" + store.path(ID).asText() + "/registers" + WHOLE_LIST;
            for (JsonNode register : wire.contentOf(wire.get(session, ofStore))) {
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
            String answer = wire.get(session, CASH_SESSIONS + "/open?registerId=" + registerId);
            return Optional.of(wire.read(answer, CashSession.class));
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
        return wire.read(wire.post(session, CASH_SESSIONS, body), CashSession.class);
    }

    @Override
    public CashSession cashSession(Session session, UUID sessionId) {
        return wire.read(wire.get(session, CASH_SESSIONS + "/" + sessionId), CashSession.class);
    }

    @Override
    public void moveCash(Session session, UUID sessionId, CashMove move) {
        Map<String, Object> body = Map.of("requestId", move.requestId().toString(),
                "type", move.takenOut() ? "CASH_OUT" : "CASH_IN", "amount", move.amount(), "reason", move.reason());
        wire.post(session, CASH_SESSIONS + "/" + sessionId + "/movements", body);
    }

    @Override
    public CashSession closeRegister(Session session, UUID sessionId, BigDecimal countedCash) {
        String closing = CASH_SESSIONS + "/" + sessionId + "/closing";
        return wire.read(wire.post(session, closing, Map.of("countedCash", countedCash)), CashSession.class);
    }

    @Override
    public Sale startSale(Session session, UUID registerId) {
        return wire.read(wire.post(session, SALES, Map.of("registerId", registerId.toString())), Sale.class);
    }

    @Override
    public Sale sale(Session session, UUID saleId) {
        return wire.read(wire.get(session, SALES + "/" + saleId), Sale.class);
    }

    @Override
    public Article article(Session session, String code) {
        return wire.read(wire.get(session, "/api/variants/by-barcode/" + Wire.asPathSegment(code)), Article.class);
    }

    @Override
    public Sale scan(Session session, UUID saleId, Scan scan) {
        String lines = SALES + "/" + saleId + "/lines";
        Map<String, String> body = Map.of("requestId", scan.requestId().toString(), "scan", scan.code());
        return wire.read(wire.post(session, lines, body), Sale.class);
    }

    @Override
    public Sale changeQuantity(Session session, SaleLineRef line, int quantity) {
        return wire.read(wire.put(session, pathOf(line), Map.of("quantity", quantity)), Sale.class);
    }

    @Override
    public Sale removeLine(Session session, SaleLineRef line) {
        return wire.read(wire.delete(session, pathOf(line)), Sale.class);
    }

    @Override
    public Sale pay(Session session, UUID saleId, Payment payment) {
        Map<String, Object> amounts = Map.of("cashReceived", payment.cashReceived(), "cardAmount",
                payment.cardAmount());
        return wire.read(wire.post(session, SALES + "/" + saleId + "/payment", amounts), Sale.class);
    }

    @Override
    public Sale abandon(Session session, UUID saleId) {
        return wire.read(wire.delete(session, SALES + "/" + saleId), Sale.class);
    }

    @Override
    public Sale hold(Session session, UUID saleId, String label) {
        Map<String, String> body = label == null ? Map.of() : Map.of("label", label);
        return wire.read(wire.post(session, SALES + "/" + saleId + "/hold", body), Sale.class);
    }

    @Override
    public Sale resume(Session session, UUID saleId, UUID registerId) {
        Map<String, String> body = Map.of("registerId", registerId.toString());
        return wire.read(wire.post(session, SALES + "/" + saleId + "/resume", body), Sale.class);
    }

    @Override
    public List<HeldSale> heldSales(Session session, CashSession till) {
        String ofRegister = SALES + "/held" + WHOLE_LIST + "&storeId=" + till.storeId() + "&registerId="
                + till.registerId();
        return wire.read(wire.get(session, ofRegister), HeldSales.class).content();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record HeldSales(List<HeldSale> content) {
    }

    private static String pathOf(SaleLineRef line) {
        return SALES + "/" + line.saleId() + "/lines/" + line.lineId();
    }
}
