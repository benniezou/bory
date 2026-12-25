package com.bory.common.utils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 缓存键标识摘要工具：用户名、令牌、IP 等标识以 SHA-256 十六进制入键，避免明文可枚举。
 *
 * @author bory
 */
public class CacheKeyUtils
{
    private CacheKeyUtils()
    {
    }

    public static String digest(String identifier)
    {
        String value = identifier == null ? "" : identifier;
        try
        {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        }
        catch (NoSuchAlgorithmException e)
        {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }
}
