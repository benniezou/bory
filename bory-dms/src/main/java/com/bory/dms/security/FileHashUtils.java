package com.bory.dms.security;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * 文件 SHA-256 计算工具（小写十六进制）。
 */
public final class FileHashUtils
{
    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private FileHashUtils()
    {
    }

    public static String sha256(Path path)
    {
        try (InputStream in = Files.newInputStream(path))
        {
            return sha256(in);
        }
        catch (IOException e)
        {
            throw new IllegalStateException("计算文件摘要失败", e);
        }
    }

    public static String sha256(InputStream inputStream)
    {
        try
        {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int read;
            while ((read = inputStream.read(buffer)) != -1)
            {
                digest.update(buffer, 0, read);
            }
            return toHex(digest.digest());
        }
        catch (IOException e)
        {
            throw new IllegalStateException("计算文件摘要失败", e);
        }
        catch (NoSuchAlgorithmException e)
        {
            throw new IllegalStateException("SHA-256 算法不可用", e);
        }
    }

    public static String sha256(byte[] bytes)
    {
        try
        {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return toHex(digest.digest(bytes));
        }
        catch (NoSuchAlgorithmException e)
        {
            throw new IllegalStateException("SHA-256 算法不可用", e);
        }
    }

    public static String toHex(byte[] bytes)
    {
        char[] out = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++)
        {
            int v = bytes[i] & 0xFF;
            out[i * 2] = HEX[v >>> 4];
            out[i * 2 + 1] = HEX[v & 0x0F];
        }
        return new String(out);
    }

    public static boolean isSha256Hex(String value)
    {
        if (value == null || value.length() != 64)
        {
            return false;
        }
        for (int i = 0; i < value.length(); i++)
        {
            char c = value.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f');
            if (!hex)
            {
                return false;
            }
        }
        return true;
    }
}
