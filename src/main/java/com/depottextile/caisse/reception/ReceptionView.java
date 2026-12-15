package com.depottextile.caisse.reception;

import com.depottextile.caisse.ui.AnimatedView;
import com.depottextile.caisse.ui.ShellView;
import javafx.scene.layout.StackPane;

public class ReceptionView extends StackPane {

    public ReceptionView(ReceptionsViewModel receptions, ReceptionScanViewModel scan, ShellView shell) {
        ReceptionsView list = new ReceptionsView(receptions, shell);
        ReceptionScanView cartons = new ReceptionScanView(scan, shell);
        receptions.whenOpened(receptionId -> {
            scan.open(receptionId);
            AnimatedView.show(this, cartons);
            cartons.focusScan();
        });
        cartons.onBack(() -> {
            receptions.load();
            AnimatedView.show(this, list);
        });
        getChildren().add(list);
    }
}
