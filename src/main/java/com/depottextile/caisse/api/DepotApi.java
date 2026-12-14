package com.depottextile.caisse.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DepotApi {

    Session logInWithPin(String username, String pin);

    List<Register> registers(Session session);

    Optional<CashSession> openSessionOf(Session session, UUID registerId);

    CashSession openRegister(Session session, UUID registerId, BigDecimal openingFloat);

    CashSession cashSession(Session session, UUID sessionId);

    void moveCash(Session session, UUID sessionId, CashMove move);

    CashSession closeRegister(Session session, UUID sessionId, BigDecimal countedCash);

    Sale startSale(Session session, UUID registerId);

    Sale sale(Session session, UUID saleId);

    Article article(Session session, String code);

    Sale scan(Session session, UUID saleId, Scan scan);

    Sale changeQuantity(Session session, SaleLineRef line, int quantity);

    Sale removeLine(Session session, SaleLineRef line);

    Sale pay(Session session, UUID saleId, Payment payment);

    Sale abandon(Session session, UUID saleId);

    Sale hold(Session session, UUID saleId, String label);

    Sale resume(Session session, UUID saleId, UUID registerId);

    List<HeldSale> heldSales(Session session, CashSession till);
}
