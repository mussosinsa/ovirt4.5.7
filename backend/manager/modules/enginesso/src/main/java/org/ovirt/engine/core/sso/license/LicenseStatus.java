package org.ovirt.engine.core.sso.license;

public enum LicenseStatus {
    /** The license may be used on this server. */
    VALID,
    /** No license has been registered yet. */
    MISSING,
    /** The license code can't be decrypted or its content is not usable. */
    INVALID,
    /** The license was issued for another server. */
    WRONG_SERVER,
    /** The license is past its expiration date. */
    EXPIRED,
    /** The private key or the server ID secrets are not installed on this server. */
    NOT_CONFIGURED
}
