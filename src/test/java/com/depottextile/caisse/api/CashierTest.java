package com.depottextile.caisse.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class CashierTest {

    @Test
    void theInitialsAreTheFirstLettersOfTheFirstTwoWords() {
        assertThat(named("Amina Benali").initials()).isEqualTo("AB");
        assertThat(named("  amina   ben ali ").initials()).isEqualTo("AB");
    }

    @Test
    void aSingleWordGivesItsFirstTwoLettersAndASingleLetterItself() {
        assertThat(named("Caissier").initials()).isEqualTo("CA");
        assertThat(named("x").initials()).isEqualTo("X");
    }

    @Test
    void aCashierWithoutANameStillHasASign() {
        assertThat(named(null).initials()).isEqualTo("?");
        assertThat(named("   ").initials()).isEqualTo("?");
    }

    private static Cashier named(String displayName) {
        return new Cashier(UUID.randomUUID(), "amina", displayName, "CASHIER");
    }

    @Test
    void aManagerAndAnAdministratorMayManageTheShopACashierMayNot() {
        assertThat(new Cashier(null, "m", "M", "MANAGER").canManage()).isTrue();
        assertThat(new Cashier(null, "a", "A", "ADMIN").canManage()).isTrue();
        assertThat(new Cashier(null, "c", "C", "CASHIER").canManage()).isFalse();
        assertThat(new Cashier(null, "x", "X", null).canManage()).isFalse();
    }
}
