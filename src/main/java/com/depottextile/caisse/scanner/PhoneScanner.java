package com.depottextile.caisse.scanner;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.i18n.Texts;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.SSLContext;

/**
 * Encrypted because a browser grants the camera to no other page; every request carries the key of the link
 * shown on the register, or any device of the shop network could fill the basket.
 */
public final class PhoneScanner implements AutoCloseable {

    static final String KEY_HEADER = "X-Depot-Scanner";
    static final String REQUEST_HEADER = "X-Depot-Request";

    private static final int LONGEST_CODE = 64;
    private static final Pattern CODE = Pattern.compile("[0-9A-Za-z-]{1," + LONGEST_CODE + "}");
    private static final Pattern REQUEST_ID = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");
    private static final Pattern TEXT = Pattern.compile("\\{\\{([a-z.-]+)}}");
    private static final String HTML = "text/html; charset=utf-8";
    private static final String PLAIN = "text/plain; charset=utf-8";
    private static final int NO_BODY = -1;
    private static final int KEY_BYTES = 16;
    private static final int WORKERS = 4;

    private final Executor screen;
    private final RecentRequests taken = new RecentRequests();
    private final HttpsServer server;
    private final ExecutorService workers;
    private volatile String key = newKey();
    private volatile Optional<ScanDesk> desk = Optional.empty();

    public PhoneScanner(InetSocketAddress at, SSLContext certificate, Executor screen) {
        this.screen = screen;
        this.server = listenOn(at, certificate);
        this.workers = Executors.newFixedThreadPool(WORKERS, this::worker);
        server.setExecutor(workers);
        server.start();
    }

    public String link() {
        InetSocketAddress at = server.getAddress();
        return "https://" + at.getAddress().getHostAddress() + ":" + at.getPort() + "/?k=" + key;
    }

    public void sendTo(ScanDesk saleOnScreen) {
        desk = Optional.of(saleOnScreen);
    }

    /** The key changes too: a phone linked by the cashier who leaves must not scan for the next one. */
    public void sendNowhere() {
        desk = Optional.empty();
        key = newKey();
    }

    @Override
    public void close() {
        server.stop(0);
        workers.shutdownNow();
    }

    private static String newKey() {
        byte[] drawn = new byte[KEY_BYTES];
        new SecureRandom().nextBytes(drawn);
        return HexFormat.of().formatHex(drawn);
    }

    private HttpsServer listenOn(InetSocketAddress at, SSLContext certificate) {
        try {
            HttpsServer listener = HttpsServer.create(at, 0);
            listener.setHttpsConfigurator(new HttpsConfigurator(certificate));
            listener.createContext("/", this::answer);
            return listener;
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private Thread worker(Runnable task) {
        Thread thread = new Thread(task, "phone-scanner-" + server.getAddress().getPort());
        thread.setDaemon(true);
        return thread;
    }

    private void answer(HttpExchange exchange) throws IOException {
        try (exchange) {
            Headers headers = exchange.getResponseHeaders();
            headers.set("Cache-Control", "no-store");
            headers.set("Referrer-Policy", "no-referrer");
            headers.set("X-Content-Type-Options", "nosniff");
            headers.set("X-Frame-Options", "DENY");
            switch (routeOf(exchange)) {
                case "GET /" -> sendPage(exchange);
                case "POST /article" -> reply(exchange, code -> deskOnScreen().describe(code));
                case "POST /scan" -> reply(exchange, code -> take(code, exchange));
                default -> exchange.sendResponseHeaders(HttpURLConnection.HTTP_NOT_FOUND, NO_BODY);
            }
        }
    }

    private String routeOf(HttpExchange exchange) {
        boolean keyInTheLink = isTheKey(exchange.getRequestURI().getQuery(), "k=" + key);
        boolean keyInTheHeader = isTheKey(exchange.getRequestHeaders().getFirst(KEY_HEADER), key);
        String route = exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath();
        return keyInTheLink || keyInTheHeader ? route : "";
    }

    /** Compared in constant time: the time an answer takes must say nothing about the key. */
    private static boolean isTheKey(String given, String expected) {
        return given != null && MessageDigest.isEqual(given.getBytes(StandardCharsets.UTF_8),
                expected.getBytes(StandardCharsets.UTF_8));
    }

    private void reply(HttpExchange exchange, UnaryOperator<String> action) throws IOException {
        try {
            sendText(exchange, HttpURLConnection.HTTP_OK, action.apply(codeIn(exchange)));
        } catch (IllegalArgumentException malformed) {
            exchange.sendResponseHeaders(HttpURLConnection.HTTP_BAD_REQUEST, NO_BODY);
        } catch (ApiException refusal) {
            sendText(exchange, HttpURLConnection.HTTP_CONFLICT, refusal.getMessage());
        }
    }

    private ScanDesk deskOnScreen() {
        return desk.orElseThrow(() -> new ApiException(Texts.get("scanner.no-sale")));
    }

    private String take(String code, HttpExchange exchange) {
        String sending = String.valueOf(exchange.getRequestHeaders().getFirst(REQUEST_HEADER));
        if (!REQUEST_ID.matcher(sending).matches()) {
            throw new IllegalArgumentException(REQUEST_HEADER);
        }
        ScanDesk receiver = deskOnScreen();
        if (taken.isNew(sending)) {
            screen.execute(() -> receiver.scan(code));
        }
        return Texts.get("scanner.sent");
    }

    private static String codeIn(HttpExchange exchange) {
        try {
            byte[] sent = exchange.getRequestBody().readNBytes(LONGEST_CODE + 1);
            String code = new String(sent, StandardCharsets.UTF_8).trim();
            if (!CODE.matcher(code).matches()) {
                throw new IllegalArgumentException("code");
            }
            return code;
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static void sendPage(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", HTML);
        write(exchange, HttpURLConnection.HTTP_OK, page());
    }

    private static void sendText(HttpExchange exchange, int status, String text) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", PLAIN);
        write(exchange, status, text);
    }

    private static void write(HttpExchange exchange, int status, String text) throws IOException {
        byte[] body = text.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }

    private static String page() throws IOException {
        try (InputStream template = PhoneScanner.class.getResourceAsStream("/scanner.html")) {
            String html = new String(template.readAllBytes(), StandardCharsets.UTF_8);
            return TEXT.matcher(html).replaceAll(text -> Matcher.quoteReplacement(Texts.get(text.group(1))));
        }
    }
}
