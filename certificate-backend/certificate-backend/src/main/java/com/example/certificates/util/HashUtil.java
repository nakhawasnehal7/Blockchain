package com.example.certificates.util;

import org.web3j.utils.Numeric;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public final class HashUtil {

    private HashUtil() {
    }

    public static byte[] sha256(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public static String toHex(byte[] bytes) {
        return Numeric.toHexString(bytes);
    }

    /** Parses a 32-byte hash given as 64 hex chars, with or without the 0x prefix. */
    public static byte[] parseHash(String hex) {
        if (hex == null || !hex.matches("^(0x)?[0-9a-fA-F]{64}$")) {
            throw new IllegalArgumentException("Hash must be 64 hex characters (32 bytes)");
        }
        return Numeric.hexStringToByteArray(hex);
    }
}
