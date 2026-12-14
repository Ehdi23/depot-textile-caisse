package com.depottextile.caisse.scanner;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.HexFormat;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;

/** Made once per address and kept: the phone is warned again each time the certificate changes. */
public final class ScannerCertificate {

    private static final String ALIAS = "scanner";
    private static final int SECRET_BYTES = 16;

    private final Path folder;

    public ScannerCertificate(Path folder) {
        this.folder = folder;
    }

    public SSLContext contextFor(String host) {
        try {
            KeyManagerFactory keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            keys.init(storeFor(host), secretOf(host));
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(keys.getKeyManagers(), null, null);
            return context;
        } catch (GeneralSecurityException | IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    KeyStore storeFor(String host) {
        Path file = folder.resolve(ALIAS + "-" + host + ".p12");
        try {
            Files.createDirectories(folder);
            if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
                Files.setPosixFilePermissions(folder, PosixFilePermissions.fromString("rwx------"));
            }
            if (!Files.exists(file) || !Files.exists(secretFileOf(host))) {
                make(host, file);
            }
            KeyStore store = KeyStore.getInstance("PKCS12");
            try (InputStream content = Files.newInputStream(file)) {
                store.load(content, secretOf(host));
            }
            return store;
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException(failure);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private Path secretFileOf(String host) {
        return folder.resolve(ALIAS + "-" + host + ".pass");
    }

    private char[] secretOf(String host) throws IOException {
        return Files.readString(secretFileOf(host)).toCharArray();
    }

    private void make(String host, Path file) throws IOException {
        Files.deleteIfExists(file);
        byte[] secret = new byte[SECRET_BYTES];
        new SecureRandom().nextBytes(secret);
        Files.writeString(secretFileOf(host), HexFormat.of().formatHex(secret));
        Process keytool = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
                "-genkeypair", "-alias", ALIAS, "-keyalg", "RSA", "-keysize", "2048", "-validity", "3650",
                "-dname", "CN=" + host, "-ext", "SAN=IP:" + host, "-storetype", "PKCS12",
                "-keystore", file.toString(), "-storepass:file", secretFileOf(host).toString())
                .redirectErrorStream(true).start();
        String said = new String(keytool.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (keytool.onExit().join().exitValue() != 0) {
            throw new IllegalStateException("keytool could not make the certificate: " + said);
        }
        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
            Files.setPosixFilePermissions(secretFileOf(host), PosixFilePermissions.fromString("rw-------"));
        }
    }
}
