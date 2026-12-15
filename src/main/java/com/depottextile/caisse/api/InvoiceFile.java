package com.depottextile.caisse.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record InvoiceFile(String contentType, long size, int pages, String reading, List<ReadLine> lines) {

    public boolean wasRead() {
        return "DONE".equals(reading);
    }

    public boolean hasNoReader() {
        return "UNAVAILABLE".equals(reading);
    }
}
