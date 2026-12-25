package com.bankand.filter;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;

/** 仅解析 IP 字面量，支持 IPv4 / IPv6 及 CIDR，避免把白名单配置当作主机名进行 DNS 查询。 */
final class IpAddressMatcher {

    private IpAddressMatcher() {
    }

    static boolean matchesAny(String address, List<String> rules) {
        byte[] candidate = parseAddress(address);
        if (candidate == null || rules == null) {
            return false;
        }
        for (String rule : rules) {
            if (matches(candidate, rule)) {
                return true;
            }
        }
        return false;
    }

    static byte[] parseAddress(String value) {
        if (value == null) {
            return null;
        }
        String address = value.trim();
        if (address.startsWith("[") && address.endsWith("]")) {
            address = address.substring(1, address.length() - 1);
        }
        int zone = address.indexOf('%');
        if (zone >= 0) {
            address = address.substring(0, zone);
        }
        if (address.isEmpty()) {
            return null;
        }
        try {
            if (address.indexOf(':') >= 0) {
                // 字符白名单保证 InetAddress 不会把输入当主机名解析。
                if (!address.matches("[0-9A-Fa-f:.]+")) {
                    return null;
                }
                return InetAddress.getByName(address).getAddress();
            }
            String[] parts = address.split("\\.", -1);
            if (parts.length != 4) {
                return null;
            }
            byte[] bytes = new byte[4];
            for (int i = 0; i < parts.length; i++) {
                if (!parts[i].matches("[0-9]{1,3}")) {
                    return null;
                }
                int octet = Integer.parseInt(parts[i]);
                if (octet > 255) {
                    return null;
                }
                bytes[i] = (byte) octet;
            }
            return InetAddress.getByAddress(bytes).getAddress();
        } catch (UnknownHostException | NumberFormatException e) {
            return null;
        }
    }

    private static boolean matches(byte[] candidate, String rule) {
        if (rule == null || rule.isBlank()) {
            return false;
        }
        String value = rule.trim();
        int slash = value.indexOf('/');
        if (slash >= 0 && slash != value.lastIndexOf('/')) {
            return false;
        }
        byte[] network = parseAddress(slash < 0 ? value : value.substring(0, slash));
        if (network == null || network.length != candidate.length) {
            return false;
        }
        int prefix = network.length * 8;
        if (slash >= 0) {
            try {
                prefix = Integer.parseInt(value.substring(slash + 1).trim());
            } catch (NumberFormatException e) {
                return false;
            }
            if (prefix < 0 || prefix > network.length * 8) {
                return false;
            }
        }
        int fullBytes = prefix / 8;
        int remainingBits = prefix % 8;
        for (int i = 0; i < fullBytes; i++) {
            if (candidate[i] != network[i]) {
                return false;
            }
        }
        if (remainingBits == 0) {
            return true;
        }
        int mask = 0xFF << (8 - remainingBits);
        return (candidate[fullBytes] & mask) == (network[fullBytes] & mask);
    }
}
