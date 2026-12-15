package com.depottextile.caisse.reception;

import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.ui.AnimatedView;
import com.depottextile.caisse.ui.ShellView;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public class ReceptionView extends StackPane {

    private static final double SPACING = 8;

    private final StackPane step = new StackPane();
    private final ToggleGroup steps = new ToggleGroup();
    private final ReceptionScanView cartons;
    private final ToggleButton toInvoice;
    private final ToggleButton toScan;
    private final ToggleButton toSort;
    private ToggleButton first;
    private Consumer<Boolean> scanning = onScreen -> { };
    private UUID current;

    public record Models(ReceptionsViewModel receptions, InvoiceViewModel invoice, InvoiceFileViewModel file,
            ReceptionScanViewModel scan,
            ReceptionSortViewModel sort, LineSortViewModel line) {

        public Models {
            file.whenRead(invoice::propose);
        }

        void openInvoice(UUID receptionId) {
            invoice.open(receptionId);
            file.open(receptionId);
        }
    }

    public ReceptionView(Models models, ShellView shell) {
        this.cartons = new ReceptionScanView(models.scan(), shell);
        InvoiceView invoice = new InvoiceView(models.invoice(), models.file(), shell);
        toInvoice = chip("reception.step.invoice", () -> show(invoice, models::openInvoice));
        toScan = chip("reception.step.scan", () -> show(cartons, models.scan()::open));
        ReceptionSortView sorting = new ReceptionSortView(models.sort(), models.line(), shell);
        toSort = chip("reception.step.sort", () -> show(sorting, models.sort()::open));
        first = toInvoice;
        Button back = link();
        VBox.setVgrow(step, Priority.ALWAYS);
        VBox opened = new VBox(SPACING + SPACING / 2, new HBox(SPACING, back, toInvoice, toScan, toSort), step);
        ReceptionsView list = new ReceptionsView(models.receptions(), shell);
        Runnable backToTheList = () -> {
            scanning.accept(false);
            models.receptions().load();
            AnimatedView.show(this, list);
        };
        back.setOnAction(event -> backToTheList.run());
        models.receptions().whenOpened(receptionId -> open(receptionId, opened));
        models.invoice().whenValidated(reception -> toScan.fire());
        cartons.onSort(toSort::fire);
        models.sort().whenValidated(backToTheList);
        sceneProperty().addListener((property, before, now) -> leftIf(now == null));
        getChildren().add(list);
    }

    private static Button link() {
        Button back = new Button(Texts.get("reception.back"));
        back.getStyleClass().add("link");
        back.setFocusTraversable(false);
        return back;
    }

    public void whenScanning(Consumer<Boolean> action) {
        scanning = action;
    }

    private void leftIf(boolean left) {
        if (left) {
            scanning.accept(false);
        }
    }

    public ReceptionView scanOnly() {
        for (ToggleButton hidden : List.of(toInvoice, toSort)) {
            hidden.setVisible(false);
            hidden.setManaged(false);
        }
        cartons.withoutSorting();
        first = toScan;
        return this;
    }

    private void open(UUID receptionId, Node opened) {
        current = receptionId;
        AnimatedView.show(this, opened);
        first.fire();
    }

    private void show(Node screen, Consumer<UUID> load) {
        load.accept(current);
        AnimatedView.show(step, screen);
        scanning.accept(screen == cartons);
        if (screen == cartons) {
            cartons.focusScan();
        }
    }

    private ToggleButton chip(String key, Runnable action) {
        ToggleButton chip = new ToggleButton(Texts.get(key));
        chip.getStyleClass().add("filter-chip");
        chip.setFocusTraversable(false);
        chip.setToggleGroup(steps);
        chip.setOnAction(event -> {
            chip.setSelected(true);
            action.run();
        });
        return chip;
    }
}
