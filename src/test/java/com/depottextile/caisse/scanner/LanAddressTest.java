package com.depottextile.caisse.scanner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import java.util.List;
import org.junit.jupiter.api.Test;

class LanAddressTest {

    @Test
    void theAddressOfTheShopNetworkIsTheFirstPrivateIpv4One() throws Exception {
        List<InetAddress> addresses = List.of(InetAddress.getByName("127.0.0.1"), InetAddress.getByName("fec0::1"),
                InetAddress.getByName("8.8.8.8"), InetAddress.getByName("192.168.1.20"),
                InetAddress.getByName("10.0.0.4"));

        assertThat(LanAddress.of(addresses)).isEqualTo(InetAddress.getByName("192.168.1.20"));
    }

    @Test
    void aComputerOnNoNetworkStopsTheStartWithASentence() throws Exception {
        List<InetAddress> alone = List.of(InetAddress.getByName("127.0.0.1"), InetAddress.getByName("::1"));

        assertThatThrownBy(() -> LanAddress.of(alone)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("aucun réseau local");
    }

    @Test
    void theAddressesOfThisComputerAreRead() {
        assertThat(LanAddress.ofThisComputer()).anyMatch(InetAddress::isLoopbackAddress);
    }
}
