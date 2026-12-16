package com.bory.gad.common.support;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;

/**
 * 写请求指纹：识别「同一个幂等键、内容却变了」的请求。
 *
 * <p>不纳入幂等键本身（它是索引不是内容）。纳入所有会落库的语义字段，
 * 字段变指纹必变，比给 DTO 手写 equals 可靠。
 */
public final class RequestFingerprint {

    private static final char SEPARATOR = '\u0001';

    private RequestFingerprint() {
    }

    /** @param parts 按固定顺序传入的语义字段，null 归一成空串 */
    public static String of(List<String> parts) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                builder.append(SEPARATOR);
            }
            String part = parts.get(i);
            builder.append(part == null ? "" : part);
        }
        return sha256Hex(builder.toString());
    }

    private static String sha256Hex(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                String value = Integer.toHexString(b & 0xFF);
                if (value.length() == 1) {
                    hex.append('0');
                }
                hex.append(value);
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 不可用，无法计算请求指纹", ex);
        }
    }
}
