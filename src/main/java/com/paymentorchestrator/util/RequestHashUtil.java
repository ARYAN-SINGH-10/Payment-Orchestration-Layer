package com.paymentorchestrator.util;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public final class RequestHashUtil {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private RequestHashUtil() {
    }

    public static String hash(byte[] requestBody) {
        return sha256(requestBody == null ? new byte[0] : requestBody);
    }

    public static String hash(String requestBody) {
        return hash(requestBody == null ? new byte[0] : requestBody.getBytes(StandardCharsets.UTF_8));
    }

    public static String hash(Object requestObject) {
        try {
            byte[] canonicalBytes = OBJECT_MAPPER.writeValueAsBytes(requestObject);
            return sha256(canonicalBytes);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Unable to hash request object", ex);
        }
    }

    private static String sha256(byte[] input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(input);
            StringBuilder builder = new StringBuilder(hashBytes.length * 2);
            for (byte hashByte : hashBytes) {
                builder.append(String.format("%02x", hashByte));
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
        }
    }
}
