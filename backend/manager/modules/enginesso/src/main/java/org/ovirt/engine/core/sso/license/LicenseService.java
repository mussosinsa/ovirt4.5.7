package org.ovirt.engine.core.sso.license;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Supplier;

import org.apache.commons.lang.StringUtils;
import org.ovirt.engine.core.sso.utils.SsoLocalConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Checks and registers the license of this server.
 */
public class LicenseService {
    private static final Logger log = LoggerFactory.getLogger(LicenseService.class);

    // A code is a single RSA block, anything longer than this can't be a license
    private static final int MAX_CODE_LENGTH = 8192;

    private final File privateKeyFile;
    private final File licenseFile;
    private final String serverIdKey;
    private final String serverIdIv;
    private final Supplier<List<String>> macAddresses;
    private final Clock clock;

    public LicenseService(SsoLocalConfig config) {
        this(config.getFile("ENGINE_LICENSE_PRIVATE_KEY"),
                config.getFile("ENGINE_LICENSE_FILE"),
                config.getProperty("ENGINE_LICENSE_SERVER_ID_KEY", true),
                config.getProperty("ENGINE_LICENSE_SERVER_ID_IV", true),
                new ServerMacAddresses(config.getProperty("ENGINE_LICENSE_NIC", true))::get,
                Clock.systemDefaultZone());
    }

    LicenseService(File privateKeyFile,
            File licenseFile,
            String serverIdKey,
            String serverIdIv,
            Supplier<List<String>> macAddresses,
            Clock clock) {
        this.privateKeyFile = privateKeyFile;
        this.licenseFile = licenseFile;
        this.serverIdKey = serverIdKey;
        this.serverIdIv = serverIdIv;
        this.macAddresses = macAddresses;
        this.clock = clock;
    }

    /**
     * Checks the registered license.
     */
    public LicenseCheckResult check() {
        LicenseCodec codec = createCodec();
        if (codec == null) {
            return new LicenseCheckResult(LicenseStatus.NOT_CONFIGURED);
        }
        if (!licenseFile.exists()) {
            return new LicenseCheckResult(LicenseStatus.MISSING);
        }
        try {
            return check(codec, Files.readString(licenseFile.toPath(), StandardCharsets.UTF_8));
        } catch (IOException ex) {
            log.error("Unable to read the license file '{}': {}", licenseFile, ex.getMessage());
            log.debug("Exception", ex);
            return new LicenseCheckResult(LicenseStatus.INVALID);
        }
    }

    /**
     * Checks the given code and stores it if it is valid for this server. A valid license is never replaced by one which
     * expires earlier.
     *
     * @return the result of the check of the given code
     * @throws IOException
     *             if the code is valid but can't be stored
     */
    public synchronized LicenseCheckResult register(String licenseCode) throws IOException {
        LicenseCodec codec = createCodec();
        if (codec == null) {
            return new LicenseCheckResult(LicenseStatus.NOT_CONFIGURED);
        }
        LicenseCheckResult result = check(codec, licenseCode);
        if (result.isValid()) {
            LicenseCheckResult current = check();
            if (current.isValid()
                    && !result.getInfo().getExpireDate().isAfter(current.getInfo().getExpireDate())) {
                return current;
            }
            store(licenseCode.replaceAll("\\s", ""));
            log.info("License registered, valid until {}", result.getInfo().getExpireDate());
        }
        return result;
    }

    /**
     * Returns the ID which has to be sent to the vendor to get a license, {@code null} if it can't be determined.
     */
    public String getServerId() {
        LicenseCodec codec = createCodec();
        List<String> addresses = macAddresses.get();
        if (codec == null || addresses.isEmpty()) {
            return null;
        }
        try {
            return codec.createServerId(addresses.get(0));
        } catch (GeneralSecurityException ex) {
            log.error("Unable to create the server ID: {}", ex.getMessage());
            log.debug("Exception", ex);
            return null;
        }
    }

    private LicenseCheckResult check(LicenseCodec codec, String licenseCode) {
        if (StringUtils.isBlank(licenseCode) || licenseCode.length() > MAX_CODE_LENGTH) {
            return new LicenseCheckResult(LicenseStatus.INVALID);
        }
        try {
            LicenseInfo info = codec.decode(licenseCode);
            if (!isIssuedForThisServer(codec, info)) {
                return new LicenseCheckResult(LicenseStatus.WRONG_SERVER, info);
            }
            if (info.getExpireDate().isBefore(LocalDate.now(clock))) {
                return new LicenseCheckResult(LicenseStatus.EXPIRED, info);
            }
            return new LicenseCheckResult(LicenseStatus.VALID, info);
        } catch (GeneralSecurityException | IOException ex) {
            // the message of the JSON parser may contain parts of the license, so it is logged only in debug level
            log.warn("The license code can't be read");
            log.debug("Exception", ex);
            return new LicenseCheckResult(LicenseStatus.INVALID);
        }
    }

    private boolean isIssuedForThisServer(LicenseCodec codec, LicenseInfo info) throws GeneralSecurityException {
        for (String address : macAddresses.get()) {
            if (codec.createServerId(address).equals(info.getServerId())) {
                return true;
            }
        }
        return false;
    }

    private LicenseCodec createCodec() {
        if (StringUtils.isEmpty(serverIdKey) || StringUtils.isEmpty(serverIdIv)) {
            log.error("ENGINE_LICENSE_SERVER_ID_KEY and ENGINE_LICENSE_SERVER_ID_IV are not configured");
            return null;
        }
        try {
            LicenseCodec codec = new LicenseCodec(
                    Files.readAllBytes(privateKeyFile.toPath()), serverIdKey, serverIdIv);
            // detects secrets of a wrong length
            codec.createServerId("");
            return codec;
        } catch (IOException | GeneralSecurityException ex) {
            log.error("Unable to use the license key '{}' or the server ID secrets: {}",
                    privateKeyFile,
                    ex.toString());
            log.debug("Exception", ex);
            return null;
        }
    }

    private void store(String licenseCode) throws IOException {
        Path target = licenseFile.toPath().toAbsolutePath();
        Files.createDirectories(target.getParent());
        // created with permissions 0600
        Path temp = Files.createTempFile(target.getParent(), "license", ".tmp");
        try {
            Files.writeString(temp, licenseCode, StandardCharsets.UTF_8);
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
