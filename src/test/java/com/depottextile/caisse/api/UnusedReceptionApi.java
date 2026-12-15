package com.depottextile.caisse.api;

import java.util.List;
import java.util.UUID;

/** A test overrides the calls its screen makes: any other call is a mistake and fails loudly. */
public class UnusedReceptionApi implements ReceptionApi {

    @Override
    public Reception create(Session session, NewReception asked) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<ReceptionSummary> drafts(Session session, UUID storeId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Reception reception(Session session, UUID id) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Reception scan(Session session, UUID receptionId, CartonScan scan) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Reception setCartons(Session session, LineRef line, Cartons cartons) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Reception removeLine(Session session, LineRef line) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Reception sort(Session session, LineRef line, Sorting sorting) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Reception validate(Session session, UUID receptionId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Reception setInvoice(Session session, UUID receptionId, List<InvoiceLine> lines) {
        throw new UnsupportedOperationException();
    }
}
