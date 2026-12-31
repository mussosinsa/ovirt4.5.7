package org.ovirt.engine.core.sso.license;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

import javax.crypto.Cipher;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LicenseServiceTest {
    private static final String KEY = "0123456789abcdef";
    private static final String IV = "fedcba9876543210";
    private static final String MAC1 = "00:1A:4A:16:01:51";
    private static final String MAC2 = "00:1A:4A:16:01:52";

    private static KeyPair keyPair;

    @TempDir
    Path dir;

    private File keyFile;
    private File licenseFile;

    @BeforeAll
    static void createKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(4096);
        keyPair = generator.generateKeyPair();
    }

    @BeforeEach
    void setUp() throws IOException {
        keyFile = dir.resolve("private.key").toFile();
        licenseFile = dir.resolve("license/license.lic").toFile();
        Files.write(keyFile.toPath(), keyPair.getPrivate().getEncoded());
    }

    private LicenseService service(String today, List<String> macs) {
        return new LicenseService(keyFile, licenseFile, KEY, IV, () -> macs,
                Clock.fixed(LocalDate.parse(today).atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
    }

    private LicenseService service(String today) {
        return service(today, Arrays.asList(MAC1, MAC2));
    }

    private String code(String expireDate, String mac) throws Exception {
        String serverId = new LicenseCodec(keyPair.getPrivate().getEncoded(), KEY, IV).createServerId(mac);
        return encrypt(String.format(
                "{\"days\":10,\"registration\":\"Dec 1, 2026 4:03:12 AM\",\"expireDate\":\"%s\","
                        + "\"licenseType\":\"TRIAL\",\"serverId\":\"%s\"}",
                expireDate,
                serverId));
    }

    private static String encrypt(String text) throws Exception {
        Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        cipher.init(Cipher.ENCRYPT_MODE, keyPair.getPublic());
        return Base64.getEncoder().encodeToString(cipher.doFinal(text.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void missing() {
        assertEquals(LicenseStatus.MISSING, service("2026-12-05").check().getStatus());
    }

    @Test
    void registerAndExpire() throws Exception {
        // line breaks are added by mail clients
        String code = code("Dec 11, 2026 4:03:12 AM", MAC1).replaceAll("(.{76})", "$1\r\n");
        assertEquals(LicenseStatus.VALID, service("2026-12-05").register(code).getStatus());

        LicenseCheckResult result = service("2026-12-11").check();
        assertEquals(LicenseStatus.VALID, result.getStatus());
        assertEquals(LocalDate.of(2026, 12, 11), result.getInfo().getExpireDate());
        assertEquals("TRIAL", result.getInfo().getLicenseType());
        assertEquals(LicenseStatus.EXPIRED, service("2026-12-12").check().getStatus());
    }

    @Test
    void dateFormatsOfDifferentJavaVersions() throws Exception {
        for (String date : Arrays.asList(
                "Dec 11, 2026 4:03:12 AM", "Dec 11, 2026, 4:03:12 AM", "Dec 11, 2026, 4:03:12\u202fAM")) {
            assertEquals(LicenseStatus.VALID, service("2026-12-05").register(code(date, MAC1)).getStatus(), date);
        }
    }

    @Test
    void allAddressesOfTheServerAreAccepted() throws Exception {
        String code = code("Dec 11, 2026 4:03:12 AM", MAC2);
        assertEquals(LicenseStatus.VALID, service("2026-12-05").register(code).getStatus());
    }

    @Test
    void unusableCodesAreNotStored() throws Exception {
        LicenseService service = service("2026-12-05");
        assertEquals(LicenseStatus.WRONG_SERVER,
                service.register(code("Dec 11, 2026 4:03:12 AM", "00:1A:4A:16:01:53")).getStatus());
        assertEquals(LicenseStatus.EXPIRED, service.register(code("Dec 4, 2026 4:03:12 AM", MAC1)).getStatus());
        for (String code : Arrays.asList(
                "", "AAAA", "not base64!", encrypt("text"), encrypt("[]"), encrypt("{}"),
                code("Foo 11, 2026", MAC1), String.join("", Collections.nCopies(9000, "A")))) {
            assertEquals(LicenseStatus.INVALID, service.register(code).getStatus(), code);
        }
        assertFalse(licenseFile.exists());
    }

    @Test
    void validLicenseIsReplacedOnlyByLongerOne() throws Exception {
        LicenseService service = service("2026-12-05");
        service.register(code("Dec 20, 2026 4:03:12 AM", MAC1));
        service.register(code("Dec 11, 2026 4:03:12 AM", MAC1));
        assertEquals(LocalDate.of(2026, 12, 20), service.check().getInfo().getExpireDate());
        service.register(code("Jan 20, 2027 4:03:12 AM", MAC1));
        assertEquals(LocalDate.of(2027, 1, 20), service.check().getInfo().getExpireDate());
    }

    @Test
    void notConfigured() throws Exception {
        String code = code("Dec 11, 2026 4:03:12 AM", MAC1);
        LicenseService noSecrets =
                new LicenseService(keyFile, licenseFile, null, "", () -> Arrays.asList(MAC1), Clock.systemUTC());
        assertEquals(LicenseStatus.NOT_CONFIGURED, noSecrets.check().getStatus());
        LicenseService wrongLength =
                new LicenseService(keyFile, licenseFile, "abc", "def", () -> Arrays.asList(MAC1), Clock.systemUTC());
        assertEquals(LicenseStatus.NOT_CONFIGURED, wrongLength.check().getStatus());
        Files.delete(keyFile.toPath());
        assertEquals(LicenseStatus.NOT_CONFIGURED, service("2026-12-05").register(code).getStatus());
        assertNull(service("2026-12-05").getServerId());
    }

    @Test
    void serverId() {
        String id = service("2026-12-05", Arrays.asList(MAC1, MAC2)).getServerId();
        assertEquals(id, service("2026-12-05", Arrays.asList(MAC1)).getServerId());
        assertNotEquals(id, service("2026-12-05", Arrays.asList(MAC2)).getServerId());
        assertNull(service("2026-12-05", Collections.emptyList()).getServerId());
    }

    @Test
    void macAddressFormat() {
        assertEquals(MAC1, ServerMacAddresses.format(new byte[] { 0, 0x1a, 0x4a, 0x16, 1, 0x51 }));
    }
}
