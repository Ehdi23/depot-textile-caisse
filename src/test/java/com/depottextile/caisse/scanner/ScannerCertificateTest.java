package com.depottextile.caisse.scanner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScannerCertificateTest {

    @TempDir
    private Path home;

    @Test
    void theFirstStartMakesACertificateForTheAddressInAFolderItCreates() throws Exception {
        Path folder = home.resolve("caisse").resolve("scanner");

        X509Certificate certificate = certificateOf(new ScannerCertificate(folder).storeFor("127.0.0.1"));

        assertThat(certificate.getSubjectX500Principal().getName()).isEqualTo("CN=127.0.0.1");
        assertThat(certificate.getSubjectAlternativeNames()).singleElement()
                .satisfies(name -> assertThat(name.get(1)).isEqualTo("127.0.0.1"));
        assertThat(folder.resolve("scanner-127.0.0.1.p12")).exists();
    }

    @Test
    void theKeyIsLongEnoughAndItsFolderIsClosedToTheOtherAccountsOfTheComputer() throws Exception {
        Path folder = home.resolve("scanner");

        X509Certificate certificate = certificateOf(new ScannerCertificate(folder).storeFor("127.0.0.1"));

        assertThat(((RSAPublicKey) certificate.getPublicKey()).getModulus().bitLength()).isEqualTo(2048);
        Assumptions.assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
        assertThat(Files.getPosixFilePermissions(folder)).isEqualTo(Set.of(PosixFilePermission.OWNER_READ,
                PosixFilePermission.OWNER_WRITE, PosixFilePermission.OWNER_EXECUTE));
    }

    @Test
    void aFolderLeftOpenByAnEarlierStartIsClosedAgain() throws Exception {
        Assumptions.assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
        new ScannerCertificate(home).storeFor("127.0.0.1");
        Files.setPosixFilePermissions(home, Set.of(PosixFilePermission.values()));

        new ScannerCertificate(home).storeFor("127.0.0.1");

        assertThat(Files.getPosixFilePermissions(home)).isEqualTo(Set.of(PosixFilePermission.OWNER_READ,
                PosixFilePermission.OWNER_WRITE, PosixFilePermission.OWNER_EXECUTE));
    }

    @Test
    void theNextStartsReuseItSoThatThePhoneIsWarnedOnce() throws Exception {
        X509Certificate first = certificateOf(new ScannerCertificate(home).storeFor("127.0.0.1"));
        X509Certificate second = certificateOf(new ScannerCertificate(home).storeFor("127.0.0.1"));

        assertThat(second).isEqualTo(first);
    }

    @Test
    void anotherAddressGetsItsOwnCertificate() throws Exception {
        ScannerCertificate certificates = new ScannerCertificate(home);

        X509Certificate one = certificateOf(certificates.storeFor("127.0.0.1"));
        X509Certificate other = certificateOf(certificates.storeFor("192.168.1.20"));

        assertThat(other.getSubjectX500Principal().getName()).isEqualTo("CN=192.168.1.20");
        assertThat(other).isNotEqualTo(one);
    }

    @Test
    void theKeyIsLockedWithARandomSecretKeptBesideItNeverWithAFixedOne() throws Exception {
        Path elsewhere = home.resolve("autre");
        new ScannerCertificate(home).storeFor("127.0.0.1");
        new ScannerCertificate(elsewhere).storeFor("127.0.0.1");

        String secret = Files.readString(home.resolve("scanner-127.0.0.1.pass"));
        assertThat(secret).matches("[0-9a-f]{32}");
        assertThat(Files.readString(elsewhere.resolve("scanner-127.0.0.1.pass"))).isNotEqualTo(secret);
    }

    @Test
    void itGivesWhatAnEncryptedListenerNeeds() {
        assertThat(new ScannerCertificate(home).contextFor("127.0.0.1").getProtocol()).isEqualTo("TLS");
    }

    @Test
    void aCertificateThatCannotBeMadeStopsTheStartWithWhatTheToolSaidAndNeverItsSecret() throws Exception {
        assertThatThrownBy(() -> new ScannerCertificate(home).storeFor("pas une adresse"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("keytool")
                .hasMessageContaining("Invalid IPAddress")
                .hasMessageNotContaining(Files.readString(home.resolve("scanner-pas une adresse.pass")));
    }

    @Test
    void theCertificateLastsForYearsSoThatThePhoneIsNotWarnedAgain() throws Exception {
        X509Certificate certificate = certificateOf(new ScannerCertificate(home).storeFor("127.0.0.1"));

        assertThat(certificate.getNotAfter().toInstant()).isAfter(Instant.now().plus(Duration.ofDays(3000)));
    }

    @Test
    void aCertificateWhoseSecretWasLostIsMadeAgainInsteadOfStoppingEveryStart() throws Exception {
        X509Certificate first = certificateOf(new ScannerCertificate(home).storeFor("127.0.0.1"));
        Files.delete(home.resolve("scanner-127.0.0.1.pass"));

        X509Certificate second = certificateOf(new ScannerCertificate(home).storeFor("127.0.0.1"));

        assertThat(second).isNotEqualTo(first);
        assertThat(new ScannerCertificate(home).contextFor("127.0.0.1").getProtocol()).isEqualTo("TLS");
    }

    @Test
    void theKeyAndItsSecretAreReadableByTheirOwnerOnly() throws Exception {
        Assumptions.assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
        new ScannerCertificate(home).storeFor("127.0.0.1");

        Set<PosixFilePermission> ownerOnly = Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);
        assertThat(Files.getPosixFilePermissions(home.resolve("scanner-127.0.0.1.p12"))).isEqualTo(ownerOnly);
        assertThat(Files.getPosixFilePermissions(home.resolve("scanner-127.0.0.1.pass"))).isEqualTo(ownerOnly);
    }

    private static X509Certificate certificateOf(KeyStore store) throws Exception {
        return (X509Certificate) store.getCertificate("scanner");
    }
}
