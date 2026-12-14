package com.depottextile.caisse.scanner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.depottextile.caisse.api.ApiException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PhoneScannerTest {

    private static final String HOST = "127.0.0.1";
    private static final String NO_SALE = "Ouvrez d'abord la caisse sur l'ordinateur.";

    @TempDir
    private static Path home;
    private static SSLContext listener;
    private static HttpClient phone;

    private final List<String> scanned = new CopyOnWriteArrayList<>();
    private final List<Runnable> waiting = new ArrayList<>();
    private final CountDownLatch slowLookupStarted = new CountDownLatch(1);
    private final CountDownLatch slowLookupMayEnd = new CountDownLatch(1);
    private final ScanDesk desk = new ScanDesk() {
        @Override
        public String describe(String code) {
            if (code.startsWith("0")) {
                throw new ApiException(404, "Aucun article ne correspond à ce code.");
            }
            if (code.equals("PANNE")) {
                throw new IllegalStateException("bug");
            }
            if (code.equals("ARGUMENT")) {
                throw new IllegalArgumentException("bug");
            }
            if (code.equals("LENT")) {
                slowLookupStarted.countDown();
                await(slowLookupMayEnd);
            }
            return "T-shirt coton - M / Noir\n1 500,00 DA de " + code;
        }

        @Override
        public void scan(String code) {
            scanned.add(code);
        }
    };
    private final PhoneScanner scanner = start(0, Runnable::run);

    @BeforeAll
    static void makeTheCertificate() throws Exception {
        ScannerCertificate certificate = new ScannerCertificate(home);
        listener = certificate.contextFor(HOST);
        TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(certificate.storeFor(HOST));
        SSLContext trusting = SSLContext.getInstance("TLS");
        trusting.init(null, trust.getTrustManagers(), null);
        phone = HttpClient.newBuilder().sslContext(trusting).build();
    }

    @AfterEach
    void stop() {
        slowLookupMayEnd.countDown();
        scanner.close();
    }

    @Test
    void theLinkNamesTheAddressAndCarriesAKeyDrawnAtEachStart() {
        try (PhoneScanner other = start(0, Runnable::run)) {
            assertThat(scanner.link()).matches("https://127\\.0\\.0\\.1:[1-9]\\d*/#k=[0-9a-f]{32}");
            assertThat(keyOf(other)).isNotEqualTo(keyOf(scanner));
        }
    }

    @Test
    void thePhoneGetsTheScanPageInFrenchWithEveryTextFilledIn() throws Exception {
        HttpResponse<String> page = phone.send(HttpRequest.newBuilder(URI.create(scanner.link())).build(),
                BodyHandlers.ofString());

        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.headers().firstValue("Content-Type")).hasValue("text/html; charset=utf-8");
        assertThat(page.body()).contains("Démarrer le scan").contains("Recherche de l'article...")
                .contains(">Envoyer à la caisse<").contains("X-Depot-Request").contains("BarcodeDetector")
                .doesNotContain("{{");
    }

    @Test
    void everyAnswerForbidsKeepingItFramingItOrLeakingTheLink() throws Exception {
        scanner.sendTo(desk);
        HttpResponse<String> page = phone.send(HttpRequest.newBuilder(URI.create(scanner.link())).build(),
                BodyHandlers.ofString());

        HttpResponse<String> keyless = phone.send(article("6130000000015", "0".repeat(32)), BodyHandlers.ofString());
        assertThat(keyless.statusCode()).isEqualTo(404);
        HttpResponse<String> malformed = ask("613 000");
        assertThat(malformed.statusCode()).isEqualTo(400);
        for (HttpResponse<String> answer : List.of(page, ask("6130000000015"), ask("0000"), keyless, malformed)) {
            assertThat(answer.headers().firstValue("Cache-Control")).hasValue("no-store");
            assertThat(answer.headers().firstValue("Referrer-Policy")).hasValue("no-referrer");
            assertThat(answer.headers().firstValue("X-Content-Type-Options")).hasValue("nosniff");
            assertThat(answer.headers().firstValue("X-Frame-Options")).hasValue("DENY");
        }
    }

    @Test
    void theKeyStaysInThePartOfTheLinkThatIsNeverSentSoThePageHoldsNoSecret() throws Exception {
        HttpResponse<String> page = phone.send(HttpRequest.newBuilder(at("/")).build(), BodyHandlers.ofString());

        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.body()).contains("location.hash").doesNotContain(keyOf(scanner));
    }

    @Test
    void theKeyGivenInTheAddressInsteadOfTheHeaderOpensNothing() throws Exception {
        scanner.sendTo(desk);
        String key = keyOf(scanner);
        HttpRequest lookup = HttpRequest.newBuilder(at("/article?k=" + key))
                .POST(BodyPublishers.ofString("6130000000015")).build();
        HttpRequest taking = HttpRequest.newBuilder(at("/scan?k=" + key))
                .header(PhoneScanner.REQUEST_HEADER, UUID.randomUUID().toString())
                .POST(BodyPublishers.ofString("6130000000015")).build();

        assertThat(status(lookup)).isEqualTo(404);
        assertThat(status(taking)).isEqualTo(404);
        assertThat(scanned).isEmpty();
    }

    @Test
    void onlyTheWholeKeyInItsExactLettersOpens() throws Exception {
        scanner.sendTo(desk);
        String key = keyOf(scanner);

        for (String wrong : List.of(key.substring(0, 8), key.substring(0, 31), key + "0", key.toUpperCase(), "")) {
            assertThat(status(scan("6130000000015", wrong))).as(wrong).isEqualTo(404);
            assertThat(status(article("6130000000015", wrong))).as(wrong).isEqualTo(404);
        }
        assertThat(scanned).isEmpty();
    }

    @Test
    void aFailureNobodyForesawIsNeverReportedAsARefusedCodeAndTheNextRequestIsAnswered() throws Exception {
        scanner.sendTo(desk);

        for (String code : List.of("PANNE", "ARGUMENT")) {
            assertThatThrownBy(() -> ask(code)).as(code).isInstanceOf(IOException.class);
        }
        assertThat(ask("6130000000015").statusCode()).isEqualTo(200);
    }

    @Test
    void aSendingRefusedBecauseNoSaleWasOpenCountsOnceTheSaleIs() throws Exception {
        String sending = UUID.randomUUID().toString();
        assertThat(status(scan(scanner, "6130000000015", sending))).isEqualTo(409);

        scanner.sendTo(desk);
        assertThat(status(scan(scanner, "6130000000015", sending))).isEqualTo(200);

        assertThat(scanned).containsExactly("6130000000015");
    }

    @Test
    void whenTheCashierLeavesTheKeyChangesSoThatAPhoneLinkedBeforeScansNoMore() throws Exception {
        scanner.sendTo(desk);
        String linkBefore = scanner.link();
        String keyBefore = keyOf(scanner);

        scanner.sendNowhere();
        scanner.sendTo(desk);

        assertThat(keyOf(scanner)).matches("[0-9a-f]{32}").isNotEqualTo(keyBefore);
        assertThat(scanner.link()).isNotEqualTo(linkBefore);
        assertThat(status(scan("6130000000015", keyBefore))).isEqualTo(404);
        assertThat(status(article("6130000000015", keyBefore))).isEqualTo(404);
        assertThat(send("6130000000015")).isEqualTo(200);
        assertThat(scanned).containsExactly("6130000000015");
    }

    @Test
    void beforeSendingThePhoneIsToldWhatTheCodeIs() throws Exception {
        scanner.sendTo(desk);

        HttpResponse<String> article = ask(" 6130000000015\n");

        assertThat(article.statusCode()).isEqualTo(200);
        assertThat(article.headers().firstValue("Content-Type")).hasValue("text/plain; charset=utf-8");
        assertThat(article.body()).isEqualTo("T-shirt coton - M / Noir\n1 500,00 DA de 6130000000015");
        assertThat(scanned).isEmpty();
    }

    @Test
    void aCodeTheRegisterRefusesComesBackWithItsSentence() throws Exception {
        scanner.sendTo(desk);

        HttpResponse<String> refusal = ask("0000");

        assertThat(refusal.statusCode()).isEqualTo(409);
        assertThat(refusal.headers().firstValue("Content-Type")).hasValue("text/plain; charset=utf-8");
        assertThat(refusal.body()).isEqualTo("Aucun article ne correspond à ce code.");
    }

    @Test
    void whileNoSaleScreenIsOpenNothingIsLookedUpNorTakenAndThePhoneIsToldWhy() throws Exception {
        HttpResponse<String> lookup = ask("6130000000015");
        assertThat(lookup.statusCode()).isEqualTo(409);
        assertThat(lookup.body()).isEqualTo(NO_SALE);

        HttpResponse<String> taking = phone.send(scan("6130000000015", keyOf(scanner)), BodyHandlers.ofString());
        assertThat(taking.statusCode()).isEqualTo(409);
        assertThat(taking.body()).isEqualTo(NO_SALE);

        scanner.sendTo(desk);
        scanner.sendNowhere();
        assertThat(ask("6130000000015").body()).isEqualTo(NO_SALE);
        assertThat(send("6130000000022")).isEqualTo(409);
        assertThat(scanned).isEmpty();
    }

    @Test
    void anArticleIsNotLookedUpForACodeThatIsNotOneNorWithoutTheKey() throws Exception {
        scanner.sendTo(desk);
        HttpRequest withoutKey = HttpRequest.newBuilder(at("/article"))
                .POST(BodyPublishers.ofString("6130000000015")).build();

        assertThat(ask("613 000").statusCode()).isEqualTo(400);
        assertThat(ask("A".repeat(65)).statusCode()).isEqualTo(400);
        assertThat(ask("A".repeat(64)).statusCode()).isEqualTo(200);
        assertThat(status(withoutKey)).isEqualTo(404);
    }

    @Test
    void aCodeSentByThePageReachesTheSaleOnScreen() throws Exception {
        scanner.sendTo(desk);

        HttpResponse<String> taken = phone.send(scan(" 6130000000015\n", keyOf(scanner)), BodyHandlers.ofString());

        assertThat(taken.statusCode()).isEqualTo(200);
        assertThat(taken.body()).isEqualTo("Envoyé à la caisse.");
        assertThat(scanned).containsExactly("6130000000015");
    }

    @Test
    void aCodeIsHandedOverOnTheScreenThreadNotOnTheOneOfTheNetwork() throws Exception {
        try (PhoneScanner queued = start(0, waiting::add)) {
            queued.sendTo(desk);

            assertThat(status(scan(queued, "A-1", UUID.randomUUID().toString()))).isEqualTo(200);

            assertThat(scanned).isEmpty();
            waiting.forEach(Runnable::run);
            assertThat(scanned).containsExactly("A-1");
        }
    }

    @Test
    void theSameSendingRepeatedCountsOnceWhileAnotherSendingOfTheSameCodeCountsAgain() throws Exception {
        scanner.sendTo(desk);
        String sending = UUID.randomUUID().toString();

        assertThat(status(scan(scanner, "6130000000015", sending))).isEqualTo(200);
        assertThat(status(scan(scanner, "6130000000015", sending))).isEqualTo(200);
        assertThat(scanned).containsExactly("6130000000015");

        assertThat(send("6130000000015")).isEqualTo(200);
        assertThat(scanned).containsExactly("6130000000015", "6130000000015");
    }

    @Test
    void theLastHundredSendingsAreRememberedAndNoMore() throws Exception {
        scanner.sendTo(desk);
        String first = UUID.randomUUID().toString();
        status(scan(scanner, "PREMIER", first));
        for (int other = 0; other < 99; other++) {
            send("AUTRE");
        }

        status(scan(scanner, "PREMIER", first));
        assertThat(scanned).filteredOn("PREMIER"::equals).hasSize(1);

        send("AUTRE");
        status(scan(scanner, "PREMIER", first));
        assertThat(scanned).filteredOn("PREMIER"::equals).hasSize(2);
    }

    @Test
    void aSendingWithoutItsNumberOrWithOneThatIsNotANumberIsRefused() throws Exception {
        scanner.sendTo(desk);
        HttpRequest unnumbered = HttpRequest.newBuilder(at("/scan")).header(PhoneScanner.KEY_HEADER, keyOf(scanner))
                .POST(BodyPublishers.ofString("6130000000015")).build();

        assertThat(status(unnumbered)).isEqualTo(400);
        assertThat(status(scan(scanner, "6130000000015", "x".repeat(36)))).isEqualTo(400);
        assertThat(status(scan(scanner, "6130000000015", UUID.randomUUID() + "0"))).isEqualTo(400);
        assertThat(status(scan(scanner, "6130000000015", UUID.randomUUID().toString().toUpperCase()))).isEqualTo(400);
        assertThat(status(scan(scanner, "6130000000015", "-".repeat(36)))).isEqualTo(400);

        assertThat(scanned).isEmpty();
    }

    @Test
    void theLongestCodeIsKeptWholeAndALongerOneIsRefused() throws Exception {
        scanner.sendTo(desk);
        String longest = "A".repeat(64);

        assertThat(send(longest)).isEqualTo(200);
        assertThat(send(longest + "A")).isEqualTo(400);

        assertThat(scanned).containsExactly(longest);
    }

    @Test
    void anEmptyCodeOrOneWithOtherSignsIsRefused() throws Exception {
        scanner.sendTo(desk);

        assertThat(send("")).isEqualTo(400);
        assertThat(send("   ")).isEqualTo(400);
        for (String strange : List.of("613<script>", "613 000", "../x", "a/b", "a.b", "a_b", "a%20b", "é")) {
            assertThat(send(strange)).as(strange).isEqualTo(400);
        }

        assertThat(scanned).isEmpty();
    }

    @Test
    void aCodeSentWithoutTheKeyOrWithAnotherOneIsNotTaken() throws Exception {
        scanner.sendTo(desk);
        HttpRequest keyless = HttpRequest.newBuilder(at("/scan"))
                .header(PhoneScanner.REQUEST_HEADER, UUID.randomUUID().toString())
                .POST(BodyPublishers.ofString("6130000000015")).build();

        assertThat(status(keyless)).isEqualTo(404);
        assertThat(status(scan("6130000000015", "0".repeat(32)))).isEqualTo(404);
        assertThat(status(scan("6130000000015", keyOf(scanner).substring(1)))).isEqualTo(404);

        assertThat(scanned).isEmpty();
    }

    @Test
    void anyOtherRequestFindsNothing() throws Exception {
        scanner.sendTo(desk);
        String key = keyOf(scanner);
        HttpRequest reading = HttpRequest.newBuilder(at("/scan")).header(PhoneScanner.KEY_HEADER, key).build();
        HttpRequest elsewhere = HttpRequest.newBuilder(at("/autre")).header(PhoneScanner.KEY_HEADER, key).build();
        HttpRequest posting = HttpRequest.newBuilder(at("/")).header(PhoneScanner.KEY_HEADER, key)
                .POST(BodyPublishers.ofString("6130000000015")).build();

        assertThat(status(reading)).isEqualTo(404);
        assertThat(status(elsewhere)).isEqualTo(404);
        assertThat(status(posting)).isEqualTo(404);
        assertThat(scanned).isEmpty();
    }

    @Test
    void aSlowLookupDoesNotKeepTheOtherRequestsWaiting() throws Exception {
        scanner.sendTo(desk);
        CompletableFuture<HttpResponse<String>> slow = phone.sendAsync(article("LENT"), BodyHandlers.ofString());
        assertThat(slowLookupStarted.await(5, TimeUnit.SECONDS)).isTrue();

        HttpResponse<String> meanwhile = phone.sendAsync(article("6130000000015"), BodyHandlers.ofString())
                .get(5, TimeUnit.SECONDS);

        assertThat(meanwhile.statusCode()).isEqualTo(200);
        slowLookupMayEnd.countDown();
        assertThat(slow.get(5, TimeUnit.SECONDS).body()).endsWith("LENT");
    }

    @Test
    void itsThreadsNeverKeepTheApplicationAliveAndEndWithIt() throws Exception {
        try (PhoneScanner other = start(0, Runnable::run)) {
            String name = "phone-scanner-" + URI.create(other.link()).getPort();
            other.sendTo(desk);
            assertThat(status(scan(other, "6130000000015", UUID.randomUUID().toString()))).isEqualTo(200);
            assertThat(threadsNamed(name)).isNotEmpty().allMatch(Thread::isDaemon);

            other.close();

            for (Thread worker : threadsNamed(name)) {
                worker.join(Duration.ofSeconds(5).toMillis());
            }
            assertThat(threadsNamed(name)).isEmpty();
        }
    }

    @Test
    void aRequestThatIsNotEncryptedGetsNoAnswer() {
        HttpRequest plain = HttpRequest.newBuilder(URI.create(scanner.link().replace("https://", "http://"))).build();

        assertThatThrownBy(() -> phone.send(plain, BodyHandlers.discarding())).isInstanceOf(IOException.class);
    }

    @Test
    void onceClosedItAnswersNoMore() {
        try (PhoneScanner closed = start(0, Runnable::run)) {
            closed.close();

            assertThatThrownBy(() -> status(scan(closed, "6130000000015", UUID.randomUUID().toString())))
                    .isInstanceOf(ConnectException.class);
        }
    }

    @Test
    void aPortAlreadyTakenStopsTheStartWithItsCause() {
        int taken = URI.create(scanner.link()).getPort();

        assertThatThrownBy(() -> start(taken, Runnable::run)).isInstanceOf(UncheckedIOException.class);
    }

    private static PhoneScanner start(int port, Executor screen) {
        return new PhoneScanner(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), listener, screen);
    }

    private static String keyOf(PhoneScanner of) {
        return of.link().substring(of.link().indexOf("k=") + 2);
    }

    private static List<Thread> threadsNamed(String name) {
        return Thread.getAllStackTraces().keySet().stream()
                .filter(thread -> thread.getName().equals(name) && thread.isAlive()).collect(Collectors.toList());
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private int send(String code) throws IOException, InterruptedException {
        return status(scan(scanner, code, UUID.randomUUID().toString()));
    }

    private HttpRequest scan(String code, String key) {
        return HttpRequest.newBuilder(at("/scan")).header(PhoneScanner.KEY_HEADER, key)
                .header(PhoneScanner.REQUEST_HEADER, UUID.randomUUID().toString())
                .POST(BodyPublishers.ofString(code)).build();
    }

    private static HttpRequest scan(PhoneScanner to, String code, String sending) {
        URI address = URI.create(to.link().replaceFirst("/#k=.*", "/scan"));
        return HttpRequest.newBuilder(address).header(PhoneScanner.KEY_HEADER, keyOf(to))
                .header(PhoneScanner.REQUEST_HEADER, sending).POST(BodyPublishers.ofString(code)).build();
    }

    private HttpRequest article(String code) {
        return article(code, keyOf(scanner));
    }

    private HttpRequest article(String code, String key) {
        return HttpRequest.newBuilder(at("/article")).header(PhoneScanner.KEY_HEADER, key)
                .POST(BodyPublishers.ofString(code)).build();
    }

    private HttpResponse<String> ask(String code) throws IOException, InterruptedException {
        return phone.send(article(code), BodyHandlers.ofString());
    }

    private int status(HttpRequest request) throws IOException, InterruptedException {
        return phone.send(request, BodyHandlers.discarding()).statusCode();
    }

    private URI at(String path) {
        return URI.create(scanner.link().replaceFirst("/#k=.*", path));
    }
}
