package com.depottextile.caisse.reception;

import com.depottextile.caisse.ui.AnimatedView;
import com.depottextile.caisse.ui.ShellView;
import javafx.scene.layout.StackPane;

public class ReceptionView extends StackPane {

    public record Models(ReceptionsViewModel receptions, ReceptionScanViewModel scan, ReceptionSortViewModel sort,
            LineSortViewModel line) {
    }

    public ReceptionView(Models models, ShellView shell) {
        ReceptionsView list = new ReceptionsView(models.receptions(), shell);
        ReceptionScanView cartons = new ReceptionScanView(models.scan(), shell);
        ReceptionSortView sorting = new ReceptionSortView(models.sort(), models.line(), shell);
        models.receptions().whenOpened(receptionId -> {
            models.scan().open(receptionId);
            models.sort().open(receptionId);
            AnimatedView.show(this, cartons);
            cartons.focusScan();
        });
        Runnable backToTheList = () -> {
            models.receptions().load();
            AnimatedView.show(this, list);
        };
        cartons.onBack(backToTheList);
        cartons.onSort(() -> show(models.sort(), sorting));
        sorting.onBack(() -> {
            models.scan().open(models.sort().receptionId());
            AnimatedView.show(this, cartons);
        });
        models.sort().whenValidated(backToTheList);
        getChildren().add(list);
    }

    private void show(ReceptionSortViewModel sort, ReceptionSortView sorting) {
        sort.open(sort.receptionId());
        AnimatedView.show(this, sorting);
    }
}
