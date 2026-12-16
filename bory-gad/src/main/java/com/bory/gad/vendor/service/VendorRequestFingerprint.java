package com.bory.gad.vendor.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;

/**
 * 写请求指纹：用于识别「同一个幂等键、内容却变了」的请求。
 *
 * <p>为什么不直接比较 DTO：DTO 没有可靠的 equals，字段增减会让比较悄悄失效；
 * 指纹是对「参与业务语义的字段」做的单向摘要，字段变了指纹一定变，比人工列举更可靠。
 *
 * <p><b>不包含</b>：幂等键本身（它是索引，不是内容）、操作人（同一操作重试时操作人不变，
 * 但把它排除掉可以让「换个人重试」也被判为同一次操作）。包含：公司、供应商、分类、
 * 名称、联系方式、地点 ID 列表、附件（文件 ID + 分类）列表等所有会落库的输入。
 */
public final class VendorRequestFingerprint {

    private static final char SEPARATOR = '\u0001';

    private VendorRequestFingerprint() {
    }

    /**
     * @param parts 按固定顺序传入的语义字段，null 会归一成空串
     * @return 64 位十六进制 SHA-256
     */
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
            // SHA-256 是 JDK 必备算法，走到这里说明运行环境异常，不能降级成可碰撞的哈希
            throw new IllegalStateException("SHA-256 不可用，无法计算请求指纹", ex);
        }
    }
}
