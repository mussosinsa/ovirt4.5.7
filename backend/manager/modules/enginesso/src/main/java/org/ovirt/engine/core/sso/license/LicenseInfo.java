package org.ovirt.engine.core.sso.license;

import java.time.LocalDate;

/**
 * Content of a decrypted license code. Only the fields used by the engine are kept.
 */
public class LicenseInfo {
    private final String licenseType;
    private final LocalDate issueDate;
    private final LocalDate expireDate;
    private final String serverId;

    public LicenseInfo(String licenseType, LocalDate issueDate, LocalDate expireDate, String serverId) {
        this.licenseType = licenseType;
        this.issueDate = issueDate;
        this.expireDate = expireDate;
        this.serverId = serverId;
    }

    public String getLicenseType() {
        return licenseType;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    /**
     * The last day on which the license is valid.
     */
    public LocalDate getExpireDate() {
        return expireDate;
    }

    public String getServerId() {
        return serverId;
    }
}
