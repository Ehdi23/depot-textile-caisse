package com.depottextile.caisse.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ReceptionLine.Quantities;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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
    private String answer = DRAFT;

    @BeforeEach
    void startAServerThatAnswersWhatTheTestDecides() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            String sent = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            received.add(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " "
                    + exchange.getRequestHeaders().getFirst("Authorization") + (sent.isEmpty() ? "" : " " + sent));
            byte[] body = answer.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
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

    private HttpReceptionApi api() {
        return new HttpReceptionApi(new Wire(URI.create("http://localhost:" + server.getAddress().getPort())));
    }
}
