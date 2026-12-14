package com.depottextile.caisse;

import com.depottextile.caisse.api.CashSession;
import com.depottextile.caisse.api.DepotApi;
import com.depottextile.caisse.api.HttpDepotApi;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.cash.CashView;
import com.depottextile.caisse.cash.CashViewModel;
import com.depottextile.caisse.held.HeldSalesView;
import com.depottextile.caisse.held.HeldSalesViewModel;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.login.LoginView;
import com.depottextile.caisse.login.LoginViewModel;
import com.depottextile.caisse.register.RegisterView;
import com.depottextile.caisse.register.RegisterViewModel;
import com.depottextile.caisse.sale.SaleView;
import com.depottextile.caisse.sale.SaleViewModel;
import com.depottextile.caisse.settings.ServerAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class App extends Application {

    private static final double WIDTH = 900;
    private static final double HEIGHT = 600;

    private final ExecutorService background = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "depot-api");
        thread.setDaemon(true);
        return thread;
    });
    private final StackPane root = new StackPane();
    private DepotApi api;

    @Override
    public void start(Stage stage) {
        api = new HttpDepotApi(ServerAddress.from(System.getProperty(ServerAddress.PROPERTY)));
        showLogin();
        stage.setTitle(Texts.get("app.title"));
        stage.setScene(new Scene(root, WIDTH, HEIGHT));
        stage.show();
    }

    @Override
    public void stop() {
        background.shutdownNow();
    }

    private void showLogin() {
        LoginViewModel model = new LoginViewModel(api, background, Platform::runLater, this::showRegister);
        root.getChildren().setAll(new LoginView(model));
    }

    private void showRegister(Session session) {
        RegisterViewModel model = new RegisterViewModel(api, session, background, Platform::runLater);
        RegisterView view = new RegisterView(model, session, cashSession -> openRegister(model, session));
        view.onLogOut(this::showLogin);
        root.getChildren().setAll(view);
        model.load();
    }

    private Node openRegister(RegisterViewModel model, Session session) {
        CashSession cashSession = model.cashSessionProperty().get();
        SaleViewModel sale = new SaleViewModel(api, session, cashSession.registerId(), background,
                Platform::runLater);
        CashViewModel cash = new CashViewModel(api, session, cashSession.id(), background, Platform::runLater);
        cash.whileASaleIsInProgress(sale::hasArticles);
        cash.whenClosed(model::closed);
        HeldSalesViewModel held = new HeldSalesViewModel(api, session, cashSession, background, Platform::runLater);
        sale.whenHeldSalesChange(held::refresh);
        held.refresh();
        BorderPane screen = new BorderPane(new SaleView(sale));
        screen.setRight(new HeldSalesView(held, sale));
        screen.setBottom(new CashView(cash));
        return screen;
    }
}
