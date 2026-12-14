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
import com.depottextile.caisse.sale.PaymentView;
import com.depottextile.caisse.sale.SaleDesk;
import com.depottextile.caisse.sale.SaleView;
import com.depottextile.caisse.sale.SaleViewModel;
import com.depottextile.caisse.scanner.LanAddress;
import com.depottextile.caisse.scanner.PhoneLinkView;
import com.depottextile.caisse.scanner.PhoneScanner;
import com.depottextile.caisse.scanner.ScannerCertificate;
import com.depottextile.caisse.settings.PhoneScannerPort;
import com.depottextile.caisse.settings.ServerAddress;
import com.depottextile.caisse.ui.AnimatedView;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class App extends Application {

    private static final double WIDTH = 1000;
    private static final double HEIGHT = 700;
    private static final double SIDE_WIDTH = 300;
    private static final double GAP = 14;

    private final ExecutorService background = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "depot-api");
        thread.setDaemon(true);
        return thread;
    });
    private final StackPane root = new StackPane();
    private DepotApi api;
    private Optional<PhoneScanner> phone = Optional.empty();

    @Override
    public void start(Stage stage) {
        api = new HttpDepotApi(ServerAddress.from(System.getProperty(ServerAddress.PROPERTY)));
        PhoneScannerPort.from(System.getProperty(PhoneScannerPort.PROPERTY))
                .ifPresent(port -> phone = Optional.of(phoneScannerOn(port)));
        showLogin();
        stage.setTitle(Texts.get("app.title"));
        Scene scene = new Scene(root, WIDTH, HEIGHT);
        scene.getStylesheets().add(App.class.getResource("/caisse.css").toExternalForm());
        stage.setScene(scene);
        stage.setMinWidth(WIDTH);
        stage.setMinHeight(HEIGHT);
        stage.show();
    }

    @Override
    public void stop() {
        phone.ifPresent(PhoneScanner::close);
        background.shutdownNow();
    }

    private static PhoneScanner phoneScannerOn(int port) {
        InetAddress address = LanAddress.of(LanAddress.ofThisComputer());
        Path folder = Path.of(System.getProperty("user.home"), ".depot-textile-caisse");
        return new PhoneScanner(new InetSocketAddress(address, port),
                new ScannerCertificate(folder).contextFor(address.getHostAddress()), Platform::runLater);
    }

    private void showLogin() {
        phone.ifPresent(PhoneScanner::sendNowhere);
        LoginViewModel model = new LoginViewModel(api, background, Platform::runLater, this::showRegister);
        AnimatedView.show(root, new LoginView(model));
    }

    private void showRegister(Session session) {
        RegisterViewModel model = new RegisterViewModel(api, session, background, Platform::runLater);
        RegisterView view = new RegisterView(model, session, cashSession -> openRegister(model, session));
        view.onLogOut(this::showLogin);
        AnimatedView.show(root, view);
        model.load();
    }

    private Node openRegister(RegisterViewModel model, Session session) {
        CashSession cashSession = model.cashSessionProperty().get();
        SaleViewModel sale = new SaleViewModel(api, session, cashSession.registerId(), background,
                Platform::runLater);
        CashViewModel cash = new CashViewModel(api, session, cashSession.id(), background, Platform::runLater);
        cash.whileASaleIsInProgress(sale::hasArticles);
        cash.whenClosed(closing -> {
            phone.ifPresent(PhoneScanner::sendNowhere);
            model.closed(closing);
        });
        phone.ifPresent(scanner -> scanner.sendTo(new SaleDesk(api, session, sale)));
        HeldSalesViewModel held = new HeldSalesViewModel(api, session, cashSession, background, Platform::runLater);
        sale.whenHeldSalesChange(held::refresh);
        held.refresh();
        BorderPane screen = new BorderPane(workArea(sale, held));
        screen.setBottom(new CashView(cash,
                phone.map(scanner -> PhoneLinkView.opener(scanner::link)).stream().toArray(Node[]::new)));
        return screen;
    }

    private static Node workArea(SaleViewModel sale, HeldSalesViewModel held) {
        HeldSalesView waiting = new HeldSalesView(held, sale);
        VBox.setVgrow(waiting, Priority.ALWAYS);
        VBox side = new VBox(GAP, new PaymentView(sale), waiting);
        side.setPrefWidth(SIDE_WIDTH);
        side.setMinWidth(SIDE_WIDTH);
        SaleView basket = new SaleView(sale);
        HBox.setHgrow(basket, Priority.ALWAYS);
        HBox work = new HBox(GAP, basket, side);
        work.getStyleClass().add("work");
        return work;
    }
}
