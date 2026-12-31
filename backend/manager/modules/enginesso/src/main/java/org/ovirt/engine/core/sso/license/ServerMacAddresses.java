package org.ovirt.engine.core.sso.license;

import java.io.IOException;
import java.net.NetworkInterface;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import org.apache.commons.lang.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Finds the MAC addresses which identify this server.
 */
public class ServerMacAddresses {
    private static final Logger log = LoggerFactory.getLogger(ServerMacAddresses.class);

    private final String nicName;

    /**
     * @param nicName
     *            name of the only network interface to use, empty to use all of them
     */
    public ServerMacAddresses(String nicName) {
        this.nicName = nicName;
    }

    /**
     * Returns the MAC addresses in the format used by the license generator ({@code 00:1A:4A:16:01:51}). Physical
     * interfaces come first, so that the first address doesn't change when bridges or other virtual interfaces are
     * created.
     */
    public List<String> get() {
        List<String> addresses = new ArrayList<>();
        try {
            List<NetworkInterface> nics = Collections.list(NetworkInterface.getNetworkInterfaces());
            nics.sort(Comparator.comparing((NetworkInterface nic) -> !isPhysical(nic))
                    .thenComparing(NetworkInterface::getIndex));
            for (NetworkInterface nic : nics) {
                if (StringUtils.isNotEmpty(nicName) && !nicName.equals(nic.getName())) {
                    continue;
                }
                byte[] address = nic.getHardwareAddress();
                if (address != null && !isAllZeros(address)) {
                    addresses.add(format(address));
                }
            }
        } catch (IOException ex) {
            log.error("Unable to read the MAC addresses of this server: {}", ex.getMessage());
            log.debug("Exception", ex);
        }
        return addresses;
    }

    private static boolean isPhysical(NetworkInterface nic) {
        return Files.exists(Paths.get("/sys/class/net", nic.getName(), "device"));
    }

    private static boolean isAllZeros(byte[] address) {
        for (byte b : address) {
            if (b != 0) {
                return false;
            }
        }
        return true;
    }

    static String format(byte[] address) {
        List<String> parts = new ArrayList<>();
        for (byte b : address) {
            parts.add(String.format("%02X", b));
        }
        return String.join(":", parts);
    }
}
