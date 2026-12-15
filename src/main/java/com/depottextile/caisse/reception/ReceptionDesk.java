package com.depottextile.caisse.reception;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.scanner.ScanDesk;

/** The phone asks from its own thread: what it needs of the screen is copied each time it changes. */
public final class ReceptionDesk implements ScanDesk {

    private final ReceptionScanViewModel model;
    private volatile String brand;
    private volatile String pieces;
    private volatile boolean scanning;

    public ReceptionDesk(ReceptionScanViewModel model) {
        this.model = model;
        this.brand = model.brandProperty().get();
        this.pieces = model.piecesPerCartonProperty().get();
        model.brandProperty().addListener((property, before, now) -> brand = now);
        model.piecesPerCartonProperty().addListener((property, before, now) -> pieces = now);
    }

    public void scanning(boolean onScreen) {
        scanning = onScreen;
    }

    @Override
    public String describe(String code) {
        if (!scanning) {
            throw new ApiException(Texts.get("reception.phone.not-scanning"));
        }
        if (brand.isBlank()) {
            throw new ApiException(Texts.get("reception.brand-required"));
        }
        return Texts.get("reception.phone.carton", code, brand.trim(), pieces.trim());
    }

    @Override
    public void scan(String code) {
        if (scanning) {
            model.codeProperty().set(code);
            model.scan();
        }
    }
}
