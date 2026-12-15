package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.ShelfLabel;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.money.Money;
import com.depottextile.caisse.scanner.QrCodeView;
import com.depottextile.caisse.ui.FormView;
import com.depottextile.caisse.ui.ShellView;
import java.util.List;
import java.util.stream.Collectors;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.ListChangeListener;
import javafx.geometry.Pos;
import javafx.print.PageLayout;
import javafx.print.PrinterJob;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

public class LabelsView extends VBox {

    private static final double SPACING = 10;
    private static final double WIDTH = 560;
    private static final double PREVIEW_HEIGHT = 220;
    private static final double LABEL_WIDTH = 170;
    private static final double LABEL_HEIGHT = 74;
    private static final int COLUMNS = 3;
    private static final int ROWS = 8;
    private static final int CODE_SIZE = 58;
    private static final double COPIES_WIDTH = 90;

    private final LabelsViewModel model;
    private final ShellView shell;
    private final StringProperty notice = new SimpleStringProperty("");

    public LabelsView(LabelsViewModel model, ShellView shell) {
        super(SPACING);
        this.model = model;
        this.shell = shell;
        FlowPane preview = new FlowPane(SPACING, SPACING);
        Runnable draw = () -> preview.getChildren().setAll(model.getLabels().stream()
                .map(label -> label(label, LABEL_WIDTH, LABEL_HEIGHT)).collect(Collectors.toList()));
        model.getLabels().addListener((ListChangeListener<ShelfLabel>) change -> draw.run());
        draw.run();
        ScrollPane scroll = new ScrollPane(preview);
        scroll.setFitToWidth(true);
        scroll.setPrefHeight(PREVIEW_HEIGHT);
        TextField copies = new TextField();
        copies.setMaxWidth(COPIES_WIDTH);
        copies.textProperty().bindBidirectional(model.copiesProperty());
        setPrefWidth(WIDTH);
        getChildren().addAll(FormView.soft("manage.labels.hint"), scroll,
                FormView.labelled("manage.labels.copies", copies));
        shell.toasts().refusalsOf(model.messageProperty());
        shell.toasts().noticesOf(notice);
    }

    public void print() {
        model.pagesOf(COLUMNS * ROWS).ifPresent(pages -> {
            PrinterJob job = PrinterJob.createPrinterJob();
            if (job == null) {
                shell.toasts().refuse(Texts.get("manage.labels.no-printer"));
            } else if (job.showPrintDialog(getScene().getWindow())) {
                send(job, pages);
            }
        });
    }

    private void send(PrinterJob job, List<List<ShelfLabel>> pages) {
        PageLayout layout = job.getJobSettings().getPageLayout();
        boolean printed = pages.stream().allMatch(page -> job.printPage(page(page, layout)));
        if (printed && job.endJob()) {
            notice.set("");
            notice.set(Texts.get("manage.labels.sent", pages.size()));
        } else {
            shell.toasts().refuse(Texts.get("manage.labels.failed"));
        }
    }

    private static Node page(List<ShelfLabel> labels, PageLayout layout) {
        GridPane page = new GridPane();
        double width = layout.getPrintableWidth() / COLUMNS;
        double height = layout.getPrintableHeight() / ROWS;
        for (int place = 0; place < labels.size(); place++) {
            page.add(label(labels.get(place), width, height), place % COLUMNS, place / COLUMNS);
        }
        return page;
    }

    private static Node label(ShelfLabel label, double width, double height) {
        Label name = new Label(label.productName());
        name.getStyleClass().add("shelf-label-name");
        Label detail = new Label(LabelsViewModel.describe(label));
        detail.getStyleClass().add("shelf-label-detail");
        Label price = new Label(Money.format(label.salePrice()));
        price.getStyleClass().add("shelf-label-price");
        HBox both = new HBox(SPACING, new QrCodeView(label.qrContent(), CODE_SIZE, 1), new VBox(name, detail, price));
        both.getStyleClass().add("shelf-label");
        both.setAlignment(Pos.CENTER_LEFT);
        both.setMinSize(width, height);
        both.setPrefSize(width, height);
        both.setMaxSize(width, height);
        return both;
    }
}
