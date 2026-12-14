package com.depottextile.caisse.scanner;

import com.depottextile.caisse.i18n.Texts;
import java.io.UncheckedIOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

public final class LanAddress {

    private LanAddress() {
    }

    public static InetAddress of(Collection<InetAddress> addresses) {
        return addresses.stream()
                .filter(address -> address instanceof Inet4Address && address.isSiteLocalAddress())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(Texts.get("scanner.no-network")));
    }

    public static List<InetAddress> ofThisComputer() {
        try {
            return NetworkInterface.networkInterfaces().flatMap(NetworkInterface::inetAddresses)
                    .collect(Collectors.toList());
        } catch (SocketException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
