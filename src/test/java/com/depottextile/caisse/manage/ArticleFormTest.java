package com.depottextile.caisse.manage;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.Named;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ArticleFormTest {

    private static final Named HAUTS = new Named(UUID.randomUUID(), "Hauts");

    private final ArticleForm form = new ArticleForm();

    @Test
    void aChoiceEmptiedByTheListIsSentAsNothing() {
        form.categoryProperty().set(null);
        form.brandProperty().set(null);

        assertThat(form.categoryId()).isNull();
        assertThat(form.brandId()).isNull();
    }

    @Test
    void theChoiceMadeGivesItsIdentifier() {
        form.categoryProperty().set(HAUTS);
        form.brandProperty().set(HAUTS);

        assertThat(form.categoryId()).isEqualTo(HAUTS.id());
        assertThat(form.brandId()).isEqualTo(HAUTS.id());
    }

    @Test
    void offeringNamesAgainReplacesTheOnesOfferedBefore() {
        form.offer(List.of(HAUTS), List.of());
        form.offer(List.of(), List.of(HAUTS));

        assertThat(form.getCategories()).containsExactly(ArticleForm.NONE);
        assertThat(form.getBrands()).containsExactly(ArticleForm.NONE, HAUTS);
    }
}
