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

    Sale startSale(Session session, UUID registerId);

    Sale sale(Session session, UUID saleId);

    Sale scan(Session session, UUID saleId, String code);

    Sale changeQuantity(Session session, SaleLineRef line, int quantity);

    Sale removeLine(Session session, SaleLineRef line);

    Sale pay(Session session, UUID saleId, Payment payment);

    Sale abandon(Session session, UUID saleId);
}
