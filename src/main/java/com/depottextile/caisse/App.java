package com.depottextile.caisse;

import com.depottextile.caisse.api.CashSession;
import com.depottextile.caisse.api.CatalogApi;
import com.depottextile.caisse.api.HttpCatalogApi;
import com.depottextile.caisse.api.HttpDepotApi;
import com.depottextile.caisse.api.HttpReceptionApi;
import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.ReceptionApi;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.Wire;
import com.depottextile.caisse.cash.CashViewModel;
import com.depottextile.caisse.desk.DeskView;
import com.depottextile.caisse.held.HeldSalesViewModel;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.login.LoginView;
import com.depottextile.caisse.login.LoginViewModel;
import com.depottextile.caisse.manage.ArticleEditViewModel;
import com.depottextile.caisse.manage.ArticleSheet;
import com.depottextile.caisse.manage.ArticleViewModel;
import com.depottextile.caisse.manage.ArticlesViewModel;
import com.depottextile.caisse.manage.CatalogueView;
import com.depottextile.caisse.manage.LabelsViewModel;
import com.depottextile.caisse.manage.ManagementView;
import com.depottextile.caisse.manage.NamesView;
import com.depottextile.caisse.manage.NamesViewModel;
import com.depottextile.caisse.manage.NewArticleViewModel;
import com.depottextile.caisse.manage.SplitViewModel;
import com.depottextile.caisse.reception.InvoiceFileViewModel;
import com.depottextile.caisse.reception.InvoiceViewModel;
import com.depottextile.caisse.reception.LineSortViewModel;
import com.depottextile.caisse.reception.ReceptionDesk;
import com.depottextile.caisse.reception.ReceptionScanViewModel;
import com.depottextile.caisse.reception.ReceptionSortViewModel;
import com.depottextile.caisse.reception.ReceptionView;
import com.depottextile.caisse.reception.ReceptionsViewModel;
import com.depottextile.caisse.register.RegisterView;
import com.depottextile.caisse.register.RegisterViewModel;
import com.depottextile.caisse.sale.SaleDesk;
import com.depottextile.caisse.sale.SaleViewModel;
import com.depottextile.caisse.scanner.LanAddress;
import com.depottextile.caisse.scanner.PhoneScanner;
import com.depottextile.caisse.scanner.ScanDesk;
import com.depottextile.caisse.scanner.ScannerCertificate;
import com.depottextile.caisse.settings.PhoneScannerPort;
import com.depottextile.caisse.settings.ServerAddress;
import com.depottextile.caisse.ui.AnimatedView;
import com.depottextile.caisse.ui.OverlayView;
import com.depottextile.caisse.ui.ShellView;
import com.depottextile.caisse.ui.ToastsView;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class App extends Application {

    private static final double WIDTH = 1000;
    private static final double HEIGHT = 700;

    private final ExecutorService background = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "depot-api");
        thread.setDaemon(true);
        return thread;
    });
    private final StackPane content = new StackPane();
    private final BooleanProperty reachable = new SimpleBooleanProperty(true);
    private final ShellView shell = new ShellView(new OverlayView(), new ToastsView(), reachable);
    private final StackPane root = new StackPane(content, shell.overlay(), shell.toasts());
    private HttpDepotApi api;
    private CatalogApi catalog;
    private ReceptionApi receptions;
    private Optional<PhoneScanner> phone = Optional.empty();
    private Runnable backToTheSale = () -> { };

    @Override
    public void start(Stage stage) {
        Wire wire = new Wire(ServerAddress.from(System.getProperty(ServerAddress.PROPERTY)));
        wire.whenReachabilityIsKnown(answered -> Platform.runLater(() -> reachable.set(answered)));
        api = new HttpDepotApi(wire);
        catalog = new HttpCatalogApi(wire);
        receptions = new HttpReceptionApi(wire);
        StackPane.setAlignment(shell.toasts(), Pos.BOTTOM_LEFT);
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
        shell.overlay().close();
        LoginViewModel model = new LoginViewModel(api, background, Platform::runLater, this::showRegister);
        AnimatedView.show(content, new LoginView(model));
    }

    private void showRegister(Session session) {
        RegisterViewModel model = new RegisterViewModel(api, session, background, Platform::runLater);
        RegisterView view = new RegisterView(model, session, shell);
        view.whenOpen(cashSession -> openRegister(model, session));
        view.onLogOut(this::showLogin);
        view.whenBackAtTheDesk(() -> backToTheSale.run());
        Supplier<UUID> store = () -> model.cashSessionProperty().get().storeId();
        if (session.user().canManage()) {
            view.offerManagement("manage.open", () -> management(session, store.get()), shell.overlay());
        } else {
            view.offerManagement("reception.open", () -> new ManagementView().under("reception.heading")
                    .with("reception", () -> reception(session, store.get()).scanOnly()), shell.overlay());
        }
        AnimatedView.show(content, view);
        model.load();
    }

    private Node management(Session session, UUID storeId) {
        ArticlesViewModel articles = new ArticlesViewModel(catalog, session, storeId, background,
                Platform::runLater);
        ArticleSheet article = new ArticleSheet(
                new ArticleViewModel(catalog, session, storeId, background, Platform::runLater),
                new ArticleEditViewModel(catalog, session, storeId, background, Platform::runLater),
                new LabelsViewModel(catalog, session, background, Platform::runLater),
                new SplitViewModel(catalog, session, storeId, background, Platform::runLater));
        articles.load();
        Supplier<NewArticleViewModel> drafts = () -> new NewArticleViewModel(catalog, session, storeId, background,
                Platform::runLater);
        return new ManagementView().under("manage.catalogue")
                .with("manage.articles", () -> catalogue(articles, article, drafts))
                .with("manage.categories", () -> names(session, NameKind.CATEGORY, "manage.categories"))
                .with("manage.brands", () -> names(session, NameKind.BRAND, "manage.brands"))
                .under("reception.heading").with("reception", () -> reception(session, storeId));
    }

    private ReceptionView reception(Session session, UUID storeId) {
        ReceptionsViewModel list = new ReceptionsViewModel(receptions, session, storeId, background,
                Platform::runLater);
        list.load();
        ReceptionScanViewModel scan = new ReceptionScanViewModel(receptions, catalog, session, background,
                Platform::runLater);
        ReceptionView view = new ReceptionView(new ReceptionView.Models(list,
                new InvoiceViewModel(receptions, catalog, session, background, Platform::runLater),
                new InvoiceFileViewModel(receptions, session, background, Platform::runLater), scan,
                new ReceptionSortViewModel(receptions, session, background, Platform::runLater),
                new LineSortViewModel(receptions, catalog, session, background, Platform::runLater)), shell);
        ReceptionDesk cartons = new ReceptionDesk(scan);
        view.whenScanning(cartons::scanning);
        phone.ifPresent(scanner -> scanner.sendTo(cartons));
        return view;
    }

    private Node catalogue(ArticlesViewModel articles, ArticleSheet sheet, Supplier<NewArticleViewModel> drafts) {
        CatalogueView view = new CatalogueView(articles, sheet, shell);
        view.offerCreation(drafts, shell, sheet.article()::open);
        return view;
    }

    private Node names(Session session, NameKind kind, String keys) {
        NamesViewModel names = new NamesViewModel(catalog, session, kind, background, Platform::runLater);
        names.load();
        return new NamesView(names, shell, keys);
    }

    private Node openRegister(RegisterViewModel model, Session session) {
        CashSession cashSession = model.cashSessionProperty().get();
        SaleViewModel sale = new SaleViewModel(api, session, cashSession.registerId(), background,
                Platform::runLater);
        CashViewModel cash = new CashViewModel(api, session, cashSession.id(), background, Platform::runLater);
        cash.whileASaleIsInProgress(sale::hasArticles);
        cash.whenClosed(closing -> {
            phone.ifPresent(PhoneScanner::sendNowhere);
            shell.overlay().close();
            model.closed(closing);
        });
        ScanDesk saleDesk = new SaleDesk(api, session, sale);
        phone.ifPresent(scanner -> scanner.sendTo(saleDesk));
        backToTheSale = () -> phone.ifPresent(scanner -> scanner.sendTo(saleDesk));
        HeldSalesViewModel held = new HeldSalesViewModel(api, session, cashSession, background, Platform::runLater);
        sale.whenHeldSalesChange(held::refresh);
        held.refresh();
        DeskView desk = new DeskView(sale, held, cash, shell);
        phone.ifPresent(scanner -> desk.offerPhone(scanner::link));
        return desk;
    }
}
