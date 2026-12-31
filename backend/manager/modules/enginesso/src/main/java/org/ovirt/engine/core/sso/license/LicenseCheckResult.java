package org.ovirt.engine.core.sso.license;

public class LicenseCheckResult {
    private final LicenseStatus status;
    private final LicenseInfo info;

    public LicenseCheckResult(LicenseStatus status) {
        this(status, null);
    }

    public LicenseCheckResult(LicenseStatus status, LicenseInfo info) {
        this.status = status;
        this.info = info;
    }

    public LicenseStatus getStatus() {
        return status;
    }

    public boolean isValid() {
        return status == LicenseStatus.VALID;
    }

    /**
     * Content of the license, {@code null} if the license couldn't be read.
     */
    public LicenseInfo getInfo() {
        return info;
    }
}
