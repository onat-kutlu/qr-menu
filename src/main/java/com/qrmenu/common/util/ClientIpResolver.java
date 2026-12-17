package com.qrmenu.common.util;

import jakarta.servlet.http.HttpServletRequest;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;

/**
 * Resolves the client address exposed by the reverse proxy, falling back to
 * the servlet remote address for direct connections.
 */
public final class ClientIpResolver {

    public static final String DEFAULT_TRUSTED_PROXIES =
            "127.0.0.1/32,::1/128,172.16.0.0/12";

    private ClientIpResolver() {
    }

    public static String resolve(HttpServletRequest request) {
        return resolve(request, DEFAULT_TRUSTED_PROXIES);
    }

    public static String resolve(HttpServletRequest request, String trustedProxies) {
        String remoteAddress = normalizedAddress(request.getRemoteAddr());
        if (remoteAddress == null || !isTrustedProxy(remoteAddress, trustedProxies)) {
            return remoteAddress;
        }

        String realIp = normalizedAddress(request.getHeader("X-Real-IP"));
        if (realIp != null) {
            return realIp;
        }

        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return normalizedAddress(forwardedFor.split(",", 2)[0]);
        }

        return remoteAddress;
    }

    private static String normalizedAddress(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String candidate = value.trim();
        if (candidate.startsWith("[") && candidate.endsWith("]")) {
            candidate = candidate.substring(1, candidate.length() - 1);
        }
        String addressCharacters = candidate;
        if (!addressCharacters.contains(".") && !addressCharacters.contains(":")) {
            return null;
        }
        if (!addressCharacters.chars().allMatch(character ->
                Character.digit(character, 16) >= 0 || character == ':' || character == '.')) {
            return null;
        }
        try {
            return InetAddress.getByName(candidate).getHostAddress();
        } catch (UnknownHostException ex) {
            return null;
        }
    }

    private static boolean isTrustedProxy(String remoteAddress, String trustedProxies) {
        if (trustedProxies == null || trustedProxies.isBlank()) {
            return false;
        }
        byte[] remoteBytes = addressBytes(remoteAddress);
        if (remoteBytes == null) {
            return false;
        }

        return Arrays.stream(trustedProxies.split(","))
                .map(String::trim)
                .filter(entry -> !entry.isBlank())
                .anyMatch(entry -> matchesCidr(remoteBytes, entry));
    }

    private static boolean matchesCidr(byte[] address, String cidr) {
        String[] parts = cidr.split("/", 2);
        byte[] network = addressBytes(parts[0]);
        if (network == null || network.length != address.length) {
            return false;
        }

        int prefixLength = parts.length == 1 ? network.length * 8 : parsePrefix(parts[1], network.length * 8);
        if (prefixLength < 0) {
            return false;
        }
        int fullBytes = prefixLength / 8;
        int remainingBits = prefixLength % 8;
        for (int index = 0; index < fullBytes; index++) {
            if (address[index] != network[index]) {
                return false;
            }
        }
        if (remainingBits == 0) {
            return true;
        }
        int mask = 0xff << (8 - remainingBits);
        return (address[fullBytes] & mask) == (network[fullBytes] & mask);
    }

    private static int parsePrefix(String value, int maximum) {
        try {
            int prefix = Integer.parseInt(value);
            return prefix >= 0 && prefix <= maximum ? prefix : -1;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private static byte[] addressBytes(String address) {
        try {
            return InetAddress.getByName(address).getAddress();
        } catch (UnknownHostException ex) {
            return null;
        }
    }
}
