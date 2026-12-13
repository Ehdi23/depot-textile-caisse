package com.depottextile.caisse.settings;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ServerAddressTest {

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void withoutAnAddressTheServerIsOnTheSameComputer(String configured) {
        assertThat(ServerAddress.from(configured)).isEqualTo(URI.create("http://localhost:8080"));
    }

    @Test
    void theConfiguredAddressIsUsedWithoutItsSpacesOrItsLastSlash() {
        assertThat(ServerAddress.from(" http://192.168.1.10:8080/ "))
                .isEqualTo(URI.create("http://192.168.1.10:8080"));
        assertThat(ServerAddress.from("http://serveur:9000")).isEqualTo(URI.create("http://serveur:9000"));
    }
}
