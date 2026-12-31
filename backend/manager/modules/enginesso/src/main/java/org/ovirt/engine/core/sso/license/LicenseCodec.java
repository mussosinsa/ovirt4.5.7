package org.ovirt.engine.core.sso.license;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Reads the license codes and creates the server IDs in the format of the license generator:
 * <ul>
 * <li>server ID: MAC address of the server, AES/CBC encrypted, Base64 encoded</li>
 * <li>license code: JSON document containing the server ID and the dates, RSA encrypted, Base64 encoded</li>
 * </ul>
 */
public class LicenseCodec {
    // The generator writes dates like "Dec 31, 2026 4:03:12 AM", the part after the year depends on its Java version.
    private static final Pattern DATE = Pattern.compile("^(\\p{Alpha}{3} \\d{1,2}, \\d{4})\\b.*");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US);

    private final PrivateKey privateKey;
    private final SecretKeySpec serverIdKey;
    private final IvParameterSpec serverIdIv;

    public LicenseCodec(byte[] pkcs8PrivateKey, String serverIdKey, String serverIdIv)
            throws GeneralSecurityException {
        this.privateKey = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(pkcs8PrivateKey));
        this.serverIdKey = new SecretKeySpec(serverIdKey.getBytes(StandardCharsets.UTF_8), "AES");
        this.serverIdIv = new IvParameterSpec(serverIdIv.getBytes(StandardCharsets.UTF_8));
    }

    public String createServerId(String macAddress) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE, serverIdKey, serverIdIv);
        return Base64.getEncoder().encodeToString(cipher.doFinal(macAddress.getBytes(StandardCharsets.UTF_8)));
    }

    /**
     * Decrypts a license code.
     *
     * @throws GeneralSecurityException
     *             if the code can't be decrypted
     * @throws IOException
     *             if the decrypted content is not a license
     */
    public LicenseInfo decode(String licenseCode) throws GeneralSecurityException, IOException {
        byte[] encrypted;
        try {
            encrypted = Base64.getDecoder().decode(licenseCode.replaceAll("\\s", ""));
        } catch (IllegalArgumentException ex) {
            throw new IOException("The license code is not Base64 encoded", ex);
        }
        Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        cipher.init(Cipher.DECRYPT_MODE, privateKey);
        JsonNode json = new ObjectMapper().readTree(
                new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8));
        if (json == null || !json.isObject()) {
            throw new IOException("The license is not a JSON object");
        }
        return new LicenseInfo(
                json.path("licenseType").asText(""),
                parseDate(json, "registration"),
                parseDate(json, "expireDate"),
                json.path("serverId").asText(""));
    }

    private static LocalDate parseDate(JsonNode json, String field) throws IOException {
        Matcher matcher = DATE.matcher(json.path(field).asText(""));
        if (!matcher.matches()) {
            throw new IOException("The license has no valid " + field);
        }
        try {
            return LocalDate.parse(matcher.group(1), DATE_FORMAT);
        } catch (DateTimeParseException ex) {
            throw new IOException("The license has no valid " + field, ex);
        }
    }
}
