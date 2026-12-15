package com.depottextile.caisse.manage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Iterator;
import java.util.List;
import org.junit.jupiter.api.Test;

class VariantDraftsTest {

    private final VariantDrafts drafts = new VariantDrafts();

    @Test
    void anArticleWithoutSizeOrColourHasOneVariant() {
        assertThat(drafts.getRows()).extracting(VariantDraft::name).containsExactly("Modèle unique");
        assertThat(drafts.getRows().get(0).size()).isNull();
        assertThat(drafts.getRows().get(0).colour()).isNull();
    }

    @Test
    void sizesAndColoursMultiplyIntoVariantsSizeFirst() {
        drafts.addSize(" M ");
        drafts.addSize("L");
        drafts.addColour("Noir");
        drafts.addColour("Blanc");

        assertThat(drafts.getSizes()).containsExactly("M", "L");
        assertThat(drafts.getColours()).containsExactly("Noir", "Blanc");
        assertThat(drafts.getRows()).extracting(VariantDraft::name)
                .containsExactly("M · Noir", "M · Blanc", "L · Noir", "L · Blanc");
    }

    @Test
    void sizesAloneOrColoursAloneGiveOneVariantEach() {
        drafts.addColour("Noir");
        assertThat(drafts.getRows()).extracting(VariantDraft::name).containsExactly("Noir");

        drafts.removeColour("Noir");
        assertThat(drafts.getRows()).extracting(VariantDraft::name).containsExactly("Modèle unique");
        drafts.addSize("40");
        drafts.addSize("42");

        assertThat(drafts.getRows()).extracting(VariantDraft::name).containsExactly("40", "42");
    }

    @Test
    void anEmptyOrAlreadyKnownValueIsNotAddedWhateverItsCase() {
        assertThat(drafts.addSize("M")).isTrue();
        assertThat(drafts.addSize(" m ")).isFalse();
        assertThat(drafts.addSize("  ")).isFalse();
        assertThat(drafts.addSize(null)).isFalse();
        assertThat(drafts.addColour("Noir")).isTrue();
        assertThat(drafts.addColour("NOIR")).isFalse();

        assertThat(drafts.getSizes()).containsExactly("M");
        assertThat(drafts.getColours()).containsExactly("Noir");
    }

    @Test
    void whatWasTypedOnAVariantStaysWhenAnotherSizeIsAddedOrRemoved() {
        drafts.addSize("M");
        drafts.getRows().get(0).barcodeProperty().set("6130000000015");
        drafts.getRows().get(0).stockProperty().set("12");

        drafts.addSize("L");
        drafts.removeSize("L");

        assertThat(drafts.getRows()).hasSize(1);
        assertThat(drafts.getRows().get(0).barcodeProperty().get()).isEqualTo("6130000000015");
        assertThat(drafts.getRows().get(0).stockProperty().get()).isEqualTo("12");
    }

    @Test
    void theMissingCodesAreFilledAndTheOnesTypedAreKept() {
        drafts.addSize("M");
        drafts.addSize("L");
        drafts.addSize("XL");
        drafts.getRows().get(1).barcodeProperty().set(" 6130000000022 ");
        Iterator<String> codes = List.of("2000000000008", "2000000000015").iterator();

        drafts.fillMissingCodes(codes::next);

        assertThat(drafts.getRows()).extracting(row -> row.barcodeProperty().get())
                .containsExactly("2000000000008", " 6130000000022 ", "2000000000015");
    }

    @Test
    void aCodeTypedOnTwoVariantsIsFoundWhateverTheSpacesAround() {
        drafts.addSize("M");
        drafts.addSize("L");
        drafts.addSize("XL");
        assertThat(drafts.codeTypedTwice()).isEmpty();

        drafts.getRows().get(0).barcodeProperty().set("613");
        drafts.getRows().get(1).barcodeProperty().set("614");
        assertThat(drafts.codeTypedTwice()).isEmpty();

        drafts.getRows().get(2).barcodeProperty().set(" 613 ");
        assertThat(drafts.codeTypedTwice()).hasValue("613");
    }

    @Test
    void aVariantGivesItsCodeTrimmedOrNothing() {
        VariantDraft draft = drafts.getRows().get(0);
        assertThat(draft.code()).isNull();

        draft.barcodeProperty().set("  613 ");
        assertThat(draft.code()).isEqualTo("613");

        draft.barcodeProperty().set("   ");
        assertThat(draft.code()).isNull();
    }
}
