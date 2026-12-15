package com.depottextile.caisse.api;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReceptionApi {

    Reception create(Session session, NewReception asked);

    List<ReceptionSummary> drafts(Session session, UUID storeId);

    Reception reception(Session session, UUID id);

    Reception scan(Session session, UUID receptionId, CartonScan scan);

    Reception setCartons(Session session, LineRef line, Cartons cartons);

    Reception removeLine(Session session, LineRef line);

    Reception sort(Session session, LineRef line, Sorting sorting);

    Reception validate(Session session, UUID receptionId);

    Reception setInvoice(Session session, UUID receptionId, List<InvoiceLine> lines);

    InvoiceFile uploadInvoice(Session session, UUID receptionId, Path file);

    Optional<InvoiceFile> invoiceFile(Session session, UUID receptionId);

    byte[] invoicePage(Session session, UUID receptionId, int page);
}
