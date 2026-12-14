package com.depottextile.caisse.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** A test overrides the calls its screen makes: any other call is a mistake and fails loudly. */
public class UnusedDepotApi implements DepotApi {

    @Override
    public Session logInWithPin(String username, String pin) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<Register> registers(Session session) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Optional<CashSession> openSessionOf(Session session, UUID registerId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public CashSession openRegister(Session session, UUID registerId, BigDecimal openingFloat) {
        throw new UnsupportedOperationException();
    }

    @Override
    public CashSession cashSession(Session session, UUID sessionId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void moveCash(Session session, UUID sessionId, CashMove move) {
        throw new UnsupportedOperationException();
    }

    @Override
    public CashSession closeRegister(Session session, UUID sessionId, BigDecimal countedCash) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Sale startSale(Session session, UUID registerId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Sale sale(Session session, UUID saleId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Article article(Session session, String code) {
        throw new AssertionError("article " + code);
    }

    @Override
    public Sale scan(Session session, UUID saleId, Scan scan) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Sale changeQuantity(Session session, SaleLineRef line, int quantity) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Sale removeLine(Session session, SaleLineRef line) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Sale pay(Session session, UUID saleId, Payment payment) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Sale abandon(Session session, UUID saleId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Sale hold(Session session, UUID saleId, String label) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Sale resume(Session session, UUID saleId, UUID registerId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<HeldSale> heldSales(Session session, CashSession till) {
        throw new UnsupportedOperationException();
    }
}
