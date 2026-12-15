package com.depottextile.caisse.manage;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.ShelfLabel;
import com.depottextile.caisse.api.UnusedCatalogApi;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LabelsViewModelTest {

    private static final Session SESSION = new Session("jeton", null, null);
    private static final UUID ROBE = UUID.randomUUID();
    private static final ShelfLabel M = label("M", "Rouge");
    private static final ShelfLabel L = label("L", null);
    private static final ShelfLabel ONLY = label(null, null);

    private final List<ShelfLabel> known = new ArrayList<>();
    private final List<UUID> asked = new ArrayList<>();
    private final List<Runnable> waiting = new ArrayList<>();
    private String refusal;
    private final LabelsViewModel model = new LabelsViewModel(new UnusedCatalogApi() {
        @Override
        public List<ShelfLabel> labels(Session session, UUID productId) {
            if (refusal != null) {
                throw new ApiException(refusal);
            }
            asked.add(productId);
            return List.copyOf(known);
        }
    }, SESSION, Runnable::run, Runnable::run);

    @Test
    void loadingShowsOneLabelForEachVariantOnSale() {
        known.addAll(List.of(M, L));

        model.load(ROBE);

        assertThat(asked).containsExactly(ROBE);
        assertThat(model.getLabels()).containsExactly(M, L);
        assertThat(model.copiesProperty().get()).isEqualTo("1");
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void aLoadThatFailsSaysWhyEvenTwiceInARow() {
        List<String> said = new ArrayList<>();
        model.messageProperty().addListener((property, before, now) -> said.add(now));
        refusal = "Produit introuvable.";

        model.load(ROBE);
        model.load(ROBE);

        assertThat(said).containsExactly("Produit introuvable.", "", "Produit introuvable.");
    }

    @Test
    void thePagesToPrintRepeatEachLabelAndFillAPageBeforeStartingAnother() {
        known.addAll(List.of(M, L));
        model.load(ROBE);
        model.copiesProperty().set(" 2 ");

        assertThat(model.pagesOf(3)).hasValue(List.of(List.of(M, M, L), List.of(L)));
        assertThat(model.pagesOf(4)).hasValue(List.of(List.of(M, M, L, L)));
        assertThat(model.pagesOf(1).orElseThrow()).hasSize(4);
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void aNumberOfCopiesOutOfReasonIsRefused() {
        known.add(M);
        model.load(ROBE);

        for (String typed : List.of("0", "51", "deux", "")) {
            model.copiesProperty().set(typed);
            assertThat(model.pagesOf(24)).isEmpty();
            assertThat(model.messageProperty().get()).isEqualTo("Indiquez de 1 à 50 exemplaires par variante.");
        }
        model.copiesProperty().set("50");
        assertThat(model.pagesOf(24).orElseThrow()).hasSize(3);
        model.copiesProperty().set("1");
        assertThat(model.pagesOf(24).orElseThrow()).hasSize(1);
    }

    @Test
    void anArticleWithoutVariantOnSaleHasNothingToPrintAndSaysSo() {
        model.load(ROBE);

        assertThat(model.pagesOf(24)).isEmpty();
        assertThat(model.messageProperty().get()).isEqualTo("Aucune variante en vente : rien à imprimer.");
    }

    @Test
    void nothingIsShownBeforeTheScreenThreadTakesIt() {
        LabelsViewModel offScreen = new LabelsViewModel(new UnusedCatalogApi() {
            @Override
            public List<ShelfLabel> labels(Session session, UUID productId) {
                return List.of(M);
            }
        }, SESSION, waiting::add, waiting::add);

        offScreen.load(ROBE);
        assertThat(waiting).hasSize(1);
        waiting.remove(0).run();

        assertThat(offScreen.getLabels()).isEmpty();
        waiting.remove(0).run();
        assertThat(offScreen.getLabels()).containsExactly(M);
    }

    @Test
    void aLabelSaysWhichVariantOfWhichArticleItIs() {
        assertThat(LabelsViewModel.describe(M)).isEqualTo("M · Rouge · RB-001");
        assertThat(LabelsViewModel.describe(L)).isEqualTo("L · RB-001");
        assertThat(LabelsViewModel.describe(ONLY)).isEqualTo("RB-001");
    }

    private static ShelfLabel label(String size, String colour) {
        return new ShelfLabel(UUID.randomUUID(), "DT1:" + size, "RB-001", "Robe d'été", "RB-" + size, null, size,
                colour, new BigDecimal("3800.00"));
    }
}
