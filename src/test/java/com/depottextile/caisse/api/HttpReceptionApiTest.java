package com.depottextile.caisse.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.depottextile.caisse.api.ReceptionLine.Quantities;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HttpReceptionApiTest {

    private static final Session SESSION = new Session("jeton-secret", null, null);
    private static final UUID STORE = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final UUID RECEPTION = UUID.fromString("60000000-0000-0000-0000-000000000001");
    private static final UUID LINE = UUID.fromString("70000000-0000-0000-0000-000000000001");
    private static final UUID BRAND = UUID.fromString("80000000-0000-0000-0000-000000000001");
    private static final UUID REQUEST = UUID.fromString("50000000-0000-0000-0000-000000000001");
    private static final String DRAFT = "{\"id\": \"" + RECEPTION + "\", \"storeId\": \"" + STORE + "\","
            + " \"label\": \"Conteneur\", \"status\": \"DRAFT\", \"invoiced\": true,"
            + " \"createdAt\": \"2026-12-15T08:00:00Z\", \"validatedAt\": null, \"lines\": [{\"id\": \"" + LINE + "\","
            + " \"brand\": {\"id\": \"" + BRAND + "\", \"name\": \"Zara\"}, \"category\": null,"
            + " \"invoiceLabel\": \"T-SHIRTS\", \"expectedQuantity\": 48, \"purchasePrice\": 850.00,"
            + " \"cartons\": {\"count\": 2, \"piecesPerCarton\": 12}, \"cartonCodes\": [\"900001\"],"
            + " \"countedQuantity\": null,"
            + " \"quantities\": {\"announced\": 48, \"real\": 24, \"gap\": -24, \"sorted\": 10},"
            + " \"parts\": [{\"id\": \"" + LINE + "\", \"productId\": null, \"productName\": \"Polo\","
            + " \"size\": \"M\", \"colour\": null, \"purchasePrice\": 850.00, \"salePrice\": 2000.00,"
            + " \"quantity\": 10}]}]}";

    private final List<String> received = new ArrayList<>();
    private HttpServer server;
    private final List<String> types = new ArrayList<>();
    private String answer = DRAFT;
    private byte[] raw;
    private int status = 200;

    @BeforeEach
    void startAServerThatAnswersWhatTheTestDecides() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            String sent = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            received.add(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " "
                    + exchange.getRequestHeaders().getFirst("Authorization") + (sent.isEmpty() ? "" : " " + sent));
            types.add(String.valueOf(exchange.getRequestHeaders().getFirst("Content-Type")));
            byte[] body = raw != null ? raw : answer.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopTheServer() {
        server.stop(0);
    }

    @Test
    void aReceptionIsReadWithItsLinesTheirQuantitiesAndTheirSorting() {
        Reception read = api().reception(SESSION, RECEPTION);

        assertThat(received).containsExactly("GET /api/receptions/" + RECEPTION + " Bearer jeton-secret");
        assertThat(read).isEqualTo(new Reception(RECEPTION, STORE, "Conteneur", "DRAFT", true,
                Instant.parse("2026-12-15T08:00:00Z"), List.of(new ReceptionLine(LINE, new Named(BRAND, "Zara"),
                        null, "T-SHIRTS", 48, new BigDecimal("850.00"), new Cartons(2, 12), List.of("900001"), null,
                        new Quantities(48, 24, -24, 10), List.of(new ReceptionPart(LINE, null, "Polo", "M", null,
                                new BigDecimal("850.00"), new BigDecimal("2000.00"), 10))))));
    }

    @Test
    void aReceptionIsCreatedWithItsOwnRequestIdentifier() {
        Reception made = api().create(SESSION, new NewReception(REQUEST, STORE, "Conteneur"));

        assertThat(made.id()).isEqualTo(RECEPTION);
        assertThat(received).containsExactly("POST /api/receptions Bearer jeton-secret {\"requestId\":\"" + REQUEST
                + "\",\"storeId\":\"" + STORE + "\",\"label\":\"Conteneur\"}");
    }

    @Test
    void theReceptionsStillOpenOfAStoreAreListed() {
        answer = "{\"content\": [{\"id\": \"" + RECEPTION + "\", \"label\": \"Conteneur\", \"status\": \"DRAFT\","
                + " \"createdAt\": \"2026-12-15T08:00:00Z\", \"lineCount\": 3, \"announcedQuantity\": 108}]}";

        assertThat(api().drafts(SESSION, STORE)).containsExactly(new ReceptionSummary(RECEPTION, "Conteneur",
                "DRAFT", Instant.parse("2026-12-15T08:00:00Z"), 3, 108));
        assertThat(received).containsExactly("GET /api/receptions?size=200&status=DRAFT&storeId=" + STORE
                + " Bearer jeton-secret");
    }

    @Test
    void aCartonIsScannedWithTheBrandInHandAndWithOrWithoutCategory() {
        Reception now = api().scan(SESSION, RECEPTION, new CartonScan(REQUEST, "900001", BRAND, null, 12));
        api().scan(SESSION, RECEPTION, new CartonScan(REQUEST, "900002", BRAND, LINE, 6));

        assertThat(now.id()).isEqualTo(RECEPTION);

        String scans = "POST /api/receptions/" + RECEPTION + "/scans Bearer jeton-secret {\"requestId\":\"" + REQUEST
                + "\",\"code\":\"";
        assertThat(received).containsExactly(
                scans + "900001\",\"brandId\":\"" + BRAND + "\",\"categoryId\":null,\"piecesPerCarton\":12}",
                scans + "900002\",\"brandId\":\"" + BRAND + "\",\"categoryId\":\"" + LINE
                        + "\",\"piecesPerCarton\":6}");
    }

    @Test
    void theCartonsOfALineAreSetAndALineIsRemovedOnItsOwnAddress() {
        Reception set = api().setCartons(SESSION, new LineRef(RECEPTION, LINE), new Cartons(3, 10));
        assertThat(set.id()).isEqualTo(RECEPTION);
        Reception left = api().removeLine(SESSION, new LineRef(RECEPTION, LINE));

        String line = "/api/receptions/" + RECEPTION + "/lines/" + LINE;
        assertThat(left.id()).isEqualTo(RECEPTION);
        assertThat(received).containsExactly(
                "PUT " + line + "/cartons Bearer jeton-secret {\"count\":3,\"piecesPerCarton\":10}",
                "DELETE " + line + " Bearer jeton-secret");
    }

    @Test
    void aLineIsSortedWhenEveryPieceCountedHasItsPlace() {
        ReceptionLine line = api().reception(SESSION, RECEPTION).lines().get(0);

        assertThat(line.isSorted()).isFalse();
        assertThat(new ReceptionLine(LINE, null, null, null, null, null, new Cartons(2, 12), List.of(), null,
                new Quantities(24, 24, 0, 24), List.of()).isSorted()).isTrue();
        assertThat(new Cartons(2, 12).pieces()).isEqualTo(24);
    }

    @Test
    void theSortingOfALineIsReplacedWithItsCountAndItsParts() {
        Reception now = api().sort(SESSION, new LineRef(RECEPTION, LINE), new Sorting(BRAND, 22, List.of(
                new SortedPart(null, "Polo", "M", null, new BigDecimal("850.00"), new BigDecimal("2000.00"), 10),
                new SortedPart(STORE, null, "XL", "Noir", null, null, 12))));

        assertThat(now.id()).isEqualTo(RECEPTION);
        assertThat(received).containsExactly("PUT /api/receptions/" + RECEPTION + "/lines/" + LINE
                + "/sorting Bearer jeton-secret {\"categoryId\":\"" + BRAND + "\",\"countedQuantity\":22,"
                + "\"parts\":[{\"productId\":null,\"productName\":\"Polo\",\"size\":\"M\",\"colour\":null,"
                + "\"purchasePrice\":850.00,\"salePrice\":2000.00,\"quantity\":10},{\"productId\":\"" + STORE
                + "\",\"productName\":null,\"size\":\"XL\",\"colour\":\"Noir\",\"purchasePrice\":null,"
                + "\"salePrice\":null,\"quantity\":12}]}");
    }

    @Test
    void aSortingWithoutCountOrCategorySaysSo() {
        api().sort(SESSION, new LineRef(RECEPTION, LINE), new Sorting(null, null, List.of()));

        assertThat(received).containsExactly("PUT /api/receptions/" + RECEPTION + "/lines/" + LINE
                + "/sorting Bearer jeton-secret {\"categoryId\":null,\"countedQuantity\":null,\"parts\":[]}");
    }

    @Test
    void aReceptionIsValidatedOnItsOwnAddress() {
        Reception now = api().validate(SESSION, RECEPTION);

        assertThat(now.id()).isEqualTo(RECEPTION);
        assertThat(received)
                .containsExactly("POST /api/receptions/" + RECEPTION + "/validation Bearer jeton-secret {}");
    }

    @Test
    void theLinesOfTheInvoiceAreReplacedInOneRequest() {
        Reception now = api().setInvoice(SESSION, RECEPTION, List.of(
                new InvoiceLine("T-SHIRTS ZARA", BRAND, null, 48, new BigDecimal("850.00"))));

        assertThat(now.id()).isEqualTo(RECEPTION);
        assertThat(received).containsExactly("PUT /api/receptions/" + RECEPTION
                + "/invoice Bearer jeton-secret {\"lines\":[{\"label\":\"T-SHIRTS ZARA\",\"brandId\":\"" + BRAND
                + "\",\"categoryId\":null,\"quantity\":48,\"purchasePrice\":850.00}]}");
    }

    @Test
    void theInvoiceFileIsSentAsAFormPartAndItsReadingComesBack(@TempDir Path folder) throws IOException {
        Path file = Files.write(folder.resolve("facture.pdf"), "%PDF-1.4 facture".getBytes(StandardCharsets.UTF_8));
        answer = "{\"contentType\": \"application/pdf\", \"size\": 16, \"pages\": 2, \"reading\": \"DONE\","
                + " \"lines\": [{\"label\": \"T-SHIRTS\", \"quantity\": 48, \"purchasePrice\": 850.00,"
                + " \"doubtful\": false}, {\"label\": \"JEANS\", \"quantity\": null, \"purchasePrice\": null,"
                + " \"doubtful\": true}]}";

        InvoiceFile read = api().uploadInvoice(SESSION, RECEPTION, file);

        assertThat(read).isEqualTo(new InvoiceFile("application/pdf", 16, 2, "DONE", List.of(
                new ReadLine("T-SHIRTS", 48, new BigDecimal("850.00"), false),
                new ReadLine("JEANS", null, null, true))));
        assertThat(read.wasRead()).isTrue();
        assertThat(read.hasNoReader()).isFalse();
        assertThat(received).hasSize(1);
        assertThat(received.get(0))
                .startsWith("POST /api/receptions/" + RECEPTION + "/invoice-file Bearer jeton-secret --depot-")
                .contains("Content-Disposition: form-data; name=\"file\"; filename=\"invoice\"\r\n")
                .contains("\r\n\r\n%PDF-1.4 facture\r\n--depot-").endsWith("--\r\n");
        String boundary = types.get(0).replace("multipart/form-data; boundary=", "");
        assertThat(boundary).startsWith("depot-");
        assertThat(received.get(0)).contains("--" + boundary + "\r\n").endsWith("--" + boundary + "--\r\n");
    }

    @Test
    void aFileThatCannotBeReadHereIsSaidWithoutAskingTheServer(@TempDir Path folder) {
        assertThatThrownBy(() -> api().uploadInvoice(SESSION, RECEPTION, folder.resolve("absente.pdf")))
                .isInstanceOf(ApiException.class).hasMessage("Ce fichier ne peut pas être lu sur cet ordinateur.");
        assertThat(received).isEmpty();
    }

    @Test
    void theStatesOfTheReadingAreTold() {
        assertThat(new InvoiceFile("image/png", 1, 1, "UNAVAILABLE", List.of()).hasNoReader()).isTrue();
        assertThat(new InvoiceFile("image/png", 1, 1, "UNAVAILABLE", List.of()).wasRead()).isFalse();
        assertThat(new InvoiceFile("image/png", 1, 1, "FAILED", List.of()).hasNoReader()).isFalse();
    }

    @Test
    void theInvoiceFileOfAReceptionIsFoundOrSaidAbsent() {
        answer = "{\"contentType\": \"image/png\", \"size\": 9, \"pages\": 1, \"reading\": \"UNAVAILABLE\","
                + " \"lines\": []}";
        assertThat(api().invoiceFile(SESSION, RECEPTION)).hasValue(new InvoiceFile("image/png", 9, 1,
                "UNAVAILABLE", List.of()));

        status = 404;
        answer = "{\"detail\": \"Aucune facture déposée.\"}";
        assertThat(api().invoiceFile(SESSION, RECEPTION)).isEmpty();

        status = 403;
        answer = "{\"detail\": \"Accès refusé.\"}";
        assertThatThrownBy(() -> api().invoiceFile(SESSION, RECEPTION)).isInstanceOf(ApiException.class)
                .hasMessage("Accès refusé.");
        assertThat(received).containsOnly("GET /api/receptions/" + RECEPTION + "/invoice-file Bearer jeton-secret");
    }

    @Test
    void aPageOfTheInvoiceComesBackAsItsPictureByteForByte() {
        raw = new byte[] {(byte) 0x89, 'P', 'N', 'G', 0, (byte) 0xff, 10};

        assertThat(api().invoicePage(SESSION, RECEPTION, 2)).isEqualTo(raw);
        assertThat(received).containsExactly("GET /api/receptions/" + RECEPTION
                + "/invoice-file/pages/2 Bearer jeton-secret");
    }

    @Test
    void aPageThatDoesNotExistIsRefusedWithTheWordsOfTheServer() {
        status = 404;
        answer = "{\"detail\": \"Cette page n'existe pas.\"}";

        assertThatThrownBy(() -> api().invoicePage(SESSION, RECEPTION, 9)).isInstanceOf(ApiException.class)
                .hasMessage("Cette page n'existe pas.");
    }

    private HttpReceptionApi api() {
        return new HttpReceptionApi(new Wire(URI.create("http://localhost:" + server.getAddress().getPort())));
    }
}
