package com.depottextile.caisse.register;

import com.depottextile.caisse.api.CashSession;
import com.depottextile.caisse.api.Register;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.register.RegisterViewModel.State;
import com.depottextile.caisse.ui.AnimatedView;
import com.depottextile.caisse.ui.DialogView;
import com.depottextile.caisse.ui.FormView;
import com.depottextile.caisse.ui.OverlayView;
import com.depottextile.caisse.ui.ShellView;
import com.depottextile.caisse.ui.TopBarView;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import javafx.beans.binding.Bindings;
import javafx.collections.ListChangeListener;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public class RegisterView extends BorderPane {

    private static final double SPACING = 10;
    private static final List<Integer> USUAL_FLOATS = List.of(3000, 5000, 10000);

    private final TopBarView bar;
    private final StackPane body = new StackPane();
    private final RegisterViewModel model;
    private Function<CashSession, Node> openScreen = session -> new Label();
    private final Button management = new Button(Texts.get("manage.open"));
    private Node desk = new Label();
    private boolean managing;
    private String openKey = "manage.open";
    private Runnable backAtTheDesk = () -> { };

    public RegisterView(RegisterViewModel model, Session session, ShellView shell) {
        this.model = model;
        this.bar = new TopBarView(session.user(), Bindings.createStringBinding(
                () -> describe(model.registerProperty().get()), model.registerProperty()), shell.serverReachable());
        setTop(bar);
        setCenter(body);
        model.messageProperty().addListener((property, before, now) -> shell.toasts().refuse(now));
        model.noticeProperty().addListener((property, before, now) -> report(now, shell));
        model.stateProperty().addListener((property, before, now) -> {
            leaveManagement();
            AnimatedView.show(body, bodyFor(now));
        });
        AnimatedView.show(body, bodyFor(model.stateProperty().get()));
    }

    public void offerManagement(String entry, Supplier<Node> screen, OverlayView overlay) {
        openKey = entry;
        management.setText(Texts.get(entry));
        management.visibleProperty().bind(model.stateProperty().isEqualTo(State.OPEN));
        management.managedProperty().bind(management.visibleProperty());
        management.setOnAction(event -> {
            managing = !managing;
            management.setText(Texts.get(managing ? "manage.back" : openKey));
            AnimatedView.show(body, managing ? screen.get() : desk);
            tellTheDeskIfBack();
        });
        bar.offer(management);
        sceneProperty().addListener((property, before, now) -> {
            if (now != null) {
                now.addEventFilter(KeyEvent.KEY_PRESSED, key -> shortcut(key, overlay));
            }
        });
    }

    private void shortcut(KeyEvent key, OverlayView overlay) {
        if (key.getCode() == KeyCode.F9 && management.isVisible() && !overlay.isOpen()) {
            management.fire();
            key.consume();
        }
    }

    public void whenBackAtTheDesk(Runnable action) {
        backAtTheDesk = action;
    }

    private void tellTheDeskIfBack() {
        if (!managing) {
            backAtTheDesk.run();
        }
    }

    private void leaveManagement() {
        managing = false;
        management.setText(Texts.get(openKey));
    }

    public void whenOpen(Function<CashSession, Node> screen) {
        openScreen = screen;
    }

    private static void report(String closing, ShellView shell) {
        if (!closing.isEmpty()) {
            shell.overlay().open(new DialogView("register.closed.title", FormView.text(closing))
                    .confirm("dialog.done", shell.overlay()::close));
        }
    }

    public void onLogOut(Runnable action) {
        bar.onLogOut(action);
    }

    private Node bodyFor(State state) {
        return switch (state) {
            case LOADING -> new Label(Texts.get("register.loading"));
            case CHOOSING -> choice();
            case CLOSED -> opening();
            case OPEN -> open();
            case UNAVAILABLE -> unavailable();
        };
    }

    private Node open() {
        desk = openScreen.apply(model.cashSessionProperty().get());
        return desk;
    }

    private Node choice() {
        VBox tiles = new VBox(SPACING);
        tiles.getChildren().setAll(tilesOf(model.getRegisters()));
        model.getRegisters().addListener((ListChangeListener<Register>) change ->
                tiles.getChildren().setAll(tilesOf(model.getRegisters())));
        return new FormView(FormView.title("register.choose"), tiles);
    }

    private List<Button> tilesOf(List<Register> registers) {
        return registers.stream().map(this::tile).collect(Collectors.toList());
    }

    private Button tile(Register register) {
        Label code = new Label(register.code());
        code.getStyleClass().add("tile-icon");
        Button tile = new Button(describe(register), code);
        tile.getStyleClass().add("tile");
        tile.setMaxWidth(Double.MAX_VALUE);
        tile.disableProperty().bind(model.busyProperty());
        tile.setOnAction(event -> model.choose(register));
        return tile;
    }

    private Node opening() {
        TextField openingFloat = new TextField();
        openingFloat.textProperty().bindBidirectional(model.openingFloatProperty());
        openingFloat.setOnAction(event -> model.openRegister());
        Button submit = new Button(Texts.get("register.open.submit"));
        submit.getStyleClass().addAll("primary", "big");
        submit.setDefaultButton(true);
        submit.setMaxWidth(Double.MAX_VALUE);
        submit.disableProperty().bind(model.busyProperty());
        submit.setOnAction(event -> model.openRegister());
        return new FormView(FormView.title("register.closed"), FormView.soft("register.closed.hint"),
                FormView.labelled("register.float", openingFloat), usualFloats(), submit);
    }

    private HBox usualFloats() {
        HBox row = new HBox(SPACING);
        for (Integer amount : USUAL_FLOATS) {
            Button quick = new Button(String.format(Locale.FRENCH, "%,d", amount));
            quick.getStyleClass().add("quick");
            quick.setMaxWidth(Double.MAX_VALUE);
            quick.setOnAction(event -> model.openingFloatProperty().set(amount.toString()));
            HBox.setHgrow(quick, Priority.ALWAYS);
            row.getChildren().add(quick);
        }
        return row;
    }

    private Node unavailable() {
        Button retry = new Button(Texts.get("register.retry"));
        retry.getStyleClass().add("primary");
        retry.setOnAction(event -> model.load());
        return retry;
    }

    private static String describe(Register register) {
        return register == null ? "" : Texts.get("register.label", register.storeName(), register.name());
    }
}
