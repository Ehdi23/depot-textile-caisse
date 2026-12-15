package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.LinkedHashMap;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class HttpReceptionApi implements ReceptionApi {

    private static final String RECEPTIONS = "/api/receptions";

    private final Wire wire;

    public HttpReceptionApi(Wire wire) {
        this.wire = wire;
    }

    @Override
    public Reception create(Session session, NewReception asked) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("requestId", asked.requestId());
        body.put("storeId", asked.storeId());
        body.put("label", asked.label());
        return wire.read(wire.post(session, RECEPTIONS, body), Reception.class);
    }

    @Override
    public List<ReceptionSummary> drafts(Session session, UUID storeId) {
        String path = RECEPTIONS + "?size=" + CatalogApi.MOST + "&status=DRAFT&storeId=" + storeId;
        return wire.read(wire.get(session, path), Summaries.class).content();
    }

    @Override
    public Reception reception(Session session, UUID id) {
        return wire.read(wire.get(session, RECEPTIONS + "/" + id), Reception.class);
    }

    @Override
    public Reception scan(Session session, UUID receptionId, CartonScan scan) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("requestId", scan.requestId());
        body.put("code", scan.code());
        body.put("brandId", scan.brandId());
        body.put("categoryId", scan.categoryId());
        body.put("piecesPerCarton", scan.piecesPerCarton());
        return wire.read(wire.post(session, RECEPTIONS + "/" + receptionId + "/scans", body), Reception.class);
    }

    @Override
    public Reception setCartons(Session session, LineRef line, Cartons cartons) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("count", cartons.count());
        body.put("piecesPerCarton", cartons.piecesPerCarton());
        return wire.read(wire.put(session, pathOf(line) + "/cartons", body), Reception.class);
    }

    @Override
    public Reception removeLine(Session session, LineRef line) {
        return wire.read(wire.delete(session, pathOf(line)), Reception.class);
    }

    @Override
    public Reception sort(Session session, LineRef line, Sorting sorting) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("categoryId", sorting.categoryId());
        body.put("countedQuantity", sorting.countedQuantity());
        body.put("parts", sorting.parts());
        return wire.read(wire.put(session, pathOf(line) + "/sorting", body), Reception.class);
    }

    @Override
    public Reception validate(Session session, UUID receptionId) {
        return wire.read(wire.post(session, RECEPTIONS + "/" + receptionId + "/validation", Map.of()),
                Reception.class);
    }

    @Override
    public Reception setInvoice(Session session, UUID receptionId, List<InvoiceLine> lines) {
        return wire.read(wire.put(session, RECEPTIONS + "/" + receptionId + "/invoice", Map.of("lines", lines)),
                Reception.class);
    }

    @Override
    public InvoiceFile uploadInvoice(Session session, UUID receptionId, Path file) {
        return wire.read(wire.upload(session, fileOf(receptionId), file), InvoiceFile.class);
    }

    @Override
    public Optional<InvoiceFile> invoiceFile(Session session, UUID receptionId) {
        try {
            return Optional.of(wire.read(wire.get(session, fileOf(receptionId)), InvoiceFile.class));
        } catch (ApiException refusal) {
            if (refusal.isNotFound()) {
                return Optional.empty();
            }
            throw refusal;
        }
    }

    @Override
    public byte[] invoicePage(Session session, UUID receptionId, int page) {
        return wire.bytes(session, fileOf(receptionId) + "/pages/" + page);
    }

    private static String fileOf(UUID receptionId) {
        return RECEPTIONS + "/" + receptionId + "/invoice-file";
    }

    private static String pathOf(LineRef line) {
        return RECEPTIONS + "/" + line.receptionId() + "/lines/" + line.lineId();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Summaries(List<ReceptionSummary> content) {
    }
}
