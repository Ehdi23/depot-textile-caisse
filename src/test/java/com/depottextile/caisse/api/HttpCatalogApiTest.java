package com.depottextile.caisse.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

class HttpCatalogApiTest {

    private static final Session SESSION = new Session("jeton-secret", null, null);
    private static final UUID STORE = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final UUID HAUTS = UUID.fromString("30000000-0000-0000-0000-000000000001");
    private static final UUID ROBE = UUID.fromString("40000000-0000-0000-0000-000000000001");
    private static final UUID JEAN = UUID.fromString("40000000-0000-0000-0000-000000000002");

    private final List<String> received = new ArrayList<>();
    private HttpServer server;
    private int status = 200;
    private String answer = "{\"content\": []}";

    @BeforeEach
    void startAServerThatAnswersWhatTheTestDecides() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            String sent = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            received.add(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " "
                    + exchange.getRequestHeaders().getFirst("Authorization") + (sent.isEmpty() ? "" : " " + sent));
            byte[] body = answer.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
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
    void theArticlesOnSaleAreAskedInOnePageAndReadWithWhatTheListShows() {
        answer = "{\"content\": [{\"id\": \"" + ROBE + "\", \"reference\": \"RB-001\", \"name\": \"Robe d'été\","
                + " \"categoryName\": \"Robes\", \"brandName\": null, \"salePrice\": 3800.00, \"active\": true,"
                + " \"alertThreshold\": 2, \"variantCount\": 3, \"later\": \"ignored\"}]}";

        List<ProductSummary> found = api().products(SESSION, new ProductQuery("", null, false));

        assertThat(received).containsExactly("GET /api/products?size=200&active=true Bearer jeton-secret");
        assertThat(found).containsExactly(new ProductSummary(ROBE, "RB-001", "Robe d'été", "Robes", null,
                new BigDecimal("3800.00"), true, 2, 3));
    }

    @Test
    void theTextTypedAndTheCategoryChosenNarrowTheQuestion() {
        api().products(SESSION, new ProductQuery("  robe d'été & co ", HAUTS, false));

        assertThat(received).containsExactly("GET /api/products?size=200&q=robe%20d%27%C3%A9t%C3%A9%20%26%20co"
                + "&categoryId=" + HAUTS + "&active=true Bearer jeton-secret");
    }

    @Test
    void askingForTheInactiveOnesTooDropsTheFilterOnTheState() {
        api().products(SESSION, new ProductQuery(null, null, true));

        assertThat(received).containsExactly("GET /api/products?size=200 Bearer jeton-secret");
    }

    @Test
    void theCategoriesAndTheBrandsAreEachReadInOnePage() {
        answer = "{\"content\": [{\"id\": \"" + HAUTS + "\", \"name\": \"Hauts\"}]}";

        assertThat(api().names(SESSION, NameKind.CATEGORY)).containsExactly(new Named(HAUTS, "Hauts"));
        assertThat(api().names(SESSION, NameKind.BRAND)).containsExactly(new Named(HAUTS, "Hauts"));
        assertThat(received).containsExactly("GET /api/categories?size=200 Bearer jeton-secret",
                "GET /api/brands?size=200 Bearer jeton-secret");
    }

    @Test
    void aBrandIsCreatedWithItsNameAndComesBackWithItsIdentifier() {
        status = 201;
        answer = "{\"id\": \"" + HAUTS + "\", \"name\": \"Zara\"}";

        assertThat(api().addName(SESSION, NameKind.BRAND, "Zara")).isEqualTo(new Named(HAUTS, "Zara"));
        assertThat(received).containsExactly("POST /api/brands Bearer jeton-secret {\"name\":\"Zara\"}");
    }

    @Test
    void aCategoryIsRenamedOnItsOwnAddress() {
        answer = "{\"id\": \"" + HAUTS + "\", \"name\": \"Vestes\"}";

        assertThat(api().rename(SESSION, NameKind.CATEGORY, new Named(HAUTS, "Vestes")))
                .isEqualTo(new Named(HAUTS, "Vestes"));
        assertThat(received).containsExactly("PUT /api/categories/" + HAUTS
                + " Bearer jeton-secret {\"name\":\"Vestes\"}");
    }

    @Test
    void aBrandIsRemovedOnItsOwnAddress() {
        status = 204;
        answer = "";

        api().removeName(SESSION, NameKind.BRAND, HAUTS);

        assertThat(received).containsExactly("DELETE /api/brands/" + HAUTS + " Bearer jeton-secret");
    }

    @Test
    void theStockOfTheArticlesShownIsAskedForTheStoreOfTheRegister() {
        answer = "[{\"productId\": \"" + ROBE + "\", \"total\": 1, \"lowest\": 0},"
                + " {\"productId\": \"" + JEAN + "\", \"total\": 10, \"lowest\": 4}]";

        List<ProductStock> stock = api().stockOf(SESSION, STORE, List.of(ROBE, JEAN));

        assertThat(received).containsExactly("GET /api/stock/stores/" + STORE + "/products?productIds=" + ROBE
                + "," + JEAN + " Bearer jeton-secret");
        assertThat(stock).containsExactly(new ProductStock(ROBE, 1, 0), new ProductStock(JEAN, 10, 4));
    }

    @Test
    void aRefusalOfTheServerIsSaidWithItsOwnWords() {
        status = 403;
        answer = "{\"detail\": \"Accès refusé.\"}";

        assertThatThrownBy(() -> api().products(SESSION, new ProductQuery("", null, true)))
                .isInstanceOf(ApiException.class).hasMessage("Accès refusé.");
    }

    @Test
    void anArticleIsReadWithItsPricesAndItsVariants() {
        answer = "{\"id\": \"" + ROBE + "\", \"reference\": \"RB-001\", \"name\": \"Robe\","
                + " \"description\": null, \"category\": {\"id\": \"" + HAUTS + "\", \"name\": \"Hauts\"},"
                + " \"brand\": null, \"purchasePrice\": 1800.00, \"salePrice\": 3800.00,"
                + " \"alertThreshold\": 2, \"active\": true, \"createdAt\": \"2026-12-01T08:00:00Z\","
                + " \"variants\": [{\"id\": \"" + JEAN + "\", \"sku\": \"RB-001-M\", \"size\": \"M\","
                + " \"colour\": null, \"barcode\": \"6130000000060\", \"active\": true}]}";

        Product product = api().product(SESSION, ROBE);

        assertThat(received).containsExactly("GET /api/products/" + ROBE + " Bearer jeton-secret");
        assertThat(product).isEqualTo(new Product(ROBE, "RB-001", "Robe", null, new Named(HAUTS, "Hauts"), null,
                new BigDecimal("1800.00"), new BigDecimal("3800.00"), 2, true,
                List.of(new Variant(JEAN, "RB-001-M", "M", null, "6130000000060", true))));
    }

    @Test
    void theStockOfAVariantIsReadStoreByStore() {
        answer = "{\"variantId\": \"" + JEAN + "\", \"total\": 9, \"stores\": [{\"variantId\": \"" + JEAN
                + "\", \"storeId\": \"" + STORE + "\", \"quantity\": 6}]}";

        VariantStock stock = api().stockOfVariant(SESSION, JEAN);

        assertThat(received).containsExactly("GET /api/stock/variants/" + JEAN + " Bearer jeton-secret");
        assertThat(stock.in(STORE)).isEqualTo(6);
        assertThat(stock.in(HAUTS)).isZero();
    }

    @Test
    void theLastMovementsOfAVariantInTheStoreAreRead() {
        answer = "{\"content\": [{\"id\": \"" + ROBE + "\", \"type\": \"SALE\", \"quantity\": -1,"
                + " \"quantityAfter\": 12, \"occurredAt\": \"2026-12-14T09:42:00Z\", \"reason\": null,"
                + " \"documentType\": \"SALE\"}]}";

        List<StockMove> moves = api().movements(SESSION, JEAN, STORE);

        assertThat(received).containsExactly("GET /api/stock/movements?size=20&variantId=" + JEAN + "&storeId="
                + STORE + " Bearer jeton-secret");
        assertThat(moves).containsExactly(new StockMove(ROBE, "SALE", -1, 12,
                Instant.parse("2026-12-14T09:42:00Z"), null));
    }

    @Test
    void anArticleIsCreatedWithItsVariantsAndWithoutTheFieldsLeftEmpty() {
        status = 201;
        answer = "{\"id\": \"" + ROBE + "\", \"reference\": \"ART-001\", \"name\": \"Chemise\","
                + " \"purchasePrice\": 1000, \"salePrice\": 2500.50, \"alertThreshold\": 3, \"active\": true,"
                + " \"variants\": []}";
        NewProduct full = new NewProduct(STORE, "CH-001", "Chemise", "Coton", HAUTS, JEAN, new BigDecimal("1000"),
                new BigDecimal("2500.50"), 3, List.of(new NewVariant("M", "Bleu", "613"),
                        new NewVariant(null, null, null)));

        Product made = api().createProduct(SESSION, full);
        api().createProduct(SESSION, new NewProduct(ROBE, null, "Robe", null, null, null, BigDecimal.ONE,
                BigDecimal.TEN, 0, List.of()));

        assertThat(made.id()).isEqualTo(ROBE);
        assertThat(received).containsExactly("POST /api/products Bearer jeton-secret {\"requestId\":\"" + STORE
                + "\",\"reference\":\"CH-001\","
                + "\"name\":\"Chemise\",\"description\":\"Coton\",\"categoryId\":\"" + HAUTS + "\","
                + "\"brandId\":\"" + JEAN + "\",\"purchasePrice\":1000,\"salePrice\":2500.50,"
                + "\"alertThreshold\":3,\"variants\":[{\"size\":\"M\",\"colour\":\"Bleu\","
                + "\"barcode\":\"613\"},{}]}",
                "POST /api/products Bearer jeton-secret {\"requestId\":\"" + ROBE + "\",\"name\":\"Robe\","
                + "\"purchasePrice\":1,"
                + "\"salePrice\":10,\"alertThreshold\":0,\"variants\":[]}");
    }

    @Test
    void aStockIsSetToWhatWasCountedWithItsReason() {
        answer = "{}";

        api().correctStock(SESSION, new StockCorrection(JEAN, STORE, 12, "Stock de départ"));

        assertThat(received).containsExactly("POST /api/stock/corrections Bearer jeton-secret {\"variantId\":\""
                + JEAN + "\",\"storeId\":\"" + STORE + "\",\"countedQuantity\":12,"
                + "\"reason\":\"Stock de départ\"}");
    }

    @Test
    void anArticleIsReplacedOnItsOwnAddressWithEveryFieldEvenTheEmptyOnes() {
        answer = "{\"id\": \"" + ROBE + "\", \"name\": \"Robe\", \"purchasePrice\": 1, \"salePrice\": 2,"
                + " \"alertThreshold\": 0, \"active\": false, \"variants\": []}";

        Product saved = api().updateProduct(SESSION, ROBE, new ProductEdit("Robe", null, HAUTS, null,
                new BigDecimal("1800.00"), new BigDecimal("3900.00"), 2, false));

        assertThat(saved.id()).isEqualTo(ROBE);
        assertThat(received).containsExactly("PUT /api/products/" + ROBE + " Bearer jeton-secret {\"name\":\"Robe\","
                + "\"description\":null,\"categoryId\":\"" + HAUTS + "\",\"brandId\":null,"
                + "\"purchasePrice\":1800.00,\"salePrice\":3900.00,\"alertThreshold\":2,\"active\":false}");
    }

    @Test
    void aVariantIsAddedUnderItsArticle() {
        status = 201;
        answer = "{\"id\": \"" + JEAN + "\", \"sku\": \"RB-L\", \"size\": \"L\", \"colour\": null,"
                + " \"barcode\": \"614\", \"active\": true}";

        Variant added = api().addVariant(SESSION, ROBE, new NewVariant("L", null, "614"));

        assertThat(added).isEqualTo(new Variant(JEAN, "RB-L", "L", null, "614", true));
        assertThat(received).containsExactly("POST /api/products/" + ROBE
                + "/variants Bearer jeton-secret {\"size\":\"L\",\"barcode\":\"614\"}");
    }

    @Test
    void aVariantIsReplacedOnItsOwnAddressWithEveryFieldEvenTheEmptyOnes() {
        answer = "{\"id\": \"" + JEAN + "\", \"sku\": \"RB-L\", \"size\": \"L\", \"colour\": null,"
                + " \"barcode\": null, \"active\": false}";

        Variant saved = api().updateVariant(SESSION, ROBE, new Variant(JEAN, "not sent", "L", null, null, false));

        assertThat(saved).isEqualTo(new Variant(JEAN, "RB-L", "L", null, null, false));
        assertThat(received).containsExactly("PUT /api/products/" + ROBE + "/variants/" + JEAN
                + " Bearer jeton-secret {\"size\":\"L\",\"colour\":null,\"barcode\":null,\"active\":false}");
    }

    @Test
    void theShelfLabelsOfAnArticleAreReadWithWhatIsPrintedOnThem() {
        answer = "[{\"variantId\": \"" + JEAN + "\", \"qrContent\": \"DT1:" + JEAN + "\","
                + " \"productReference\": \"RB-001\", \"productName\": \"Robe\", \"sku\": \"RB-M\","
                + " \"barcode\": null, \"size\": \"M\", \"colour\": null, \"salePrice\": 3800.00}]";

        List<ShelfLabel> labels = api().labels(SESSION, ROBE);

        assertThat(received).containsExactly("GET /api/products/" + ROBE + "/labels Bearer jeton-secret");
        assertThat(labels).containsExactly(new ShelfLabel(JEAN, "DT1:" + JEAN, "RB-001", "Robe", "RB-M", null, "M",
                null, new BigDecimal("3800.00")));
    }

    @Test
    void aLotIsSplitInOneRequestThatCarriesItsOwnIdentifier() {
        status = 201;
        answer = "{}";
        UUID request = UUID.fromString("50000000-0000-0000-0000-000000000001");

        api().splitStock(SESSION, new StockSplit(request, STORE, JEAN,
                List.of(new SplitPart("M", "Rouge", 12), new SplitPart(null, "Bleu", 10))));

        assertThat(received).containsExactly("POST /api/stock/splits Bearer jeton-secret {\"requestId\":\"" + request
                + "\",\"storeId\":\"" + STORE + "\",\"variantId\":\"" + JEAN + "\",\"parts\":["
                + "{\"size\":\"M\",\"colour\":\"Rouge\",\"quantity\":12},"
                + "{\"size\":null,\"colour\":\"Bleu\",\"quantity\":10}]}");
    }

    private HttpCatalogApi api() {
        return new HttpCatalogApi(new Wire(URI.create("http://localhost:" + server.getAddress().getPort())));
    }
}
