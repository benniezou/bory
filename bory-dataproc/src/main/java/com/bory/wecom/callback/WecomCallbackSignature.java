package com.bory.wecom.callback;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/**
 * 企业微信回调消息签名：{@code sha1(sort(token, timestamp, nonce, encrypt))}。
 *
 * <p>官方文档：https://developer.work.weixin.qq.com/document/path/90968
 * <ul>
 *   <li>sort 指对四个<b>参数值</b>按字母字典序升序排列后直接拼接（无分隔符）；</li>
 *   <li>SHA-1 结果按每字节 {@code %02x} 小写十六进制输出，共 40 字符；</li>
 *   <li>GET 验证 URL 时 {@code encrypt = echostr}，POST 接收消息时 {@code encrypt = <Encrypt>}。</li>
 * </ul>
 *
 * <p>签名比对必须使用恒定时间比较，避免时序侧信道；且只以签名判定，不依赖任何用户可控的错误描述。
 * Token 本身是共享密钥，不参与 hash 之外的任何输出，也不进日志。
 *
 * @author bory
 */
public final class WecomCallbackSignature
{
    private static final char[] HEX = "0123456789abcdef".toCharArray();
    private static final int SIGNATURE_LENGTH = 40;

    private WecomCallbackSignature()
    {
    }

    /** 计算消息签名；任一参数为空返回 null，便于调用方 fail-closed。 */
    public static String sign(String token, String timestamp, String nonce, String encrypt)
    {
        if (isBlank(token) || isBlank(timestamp) || isBlank(nonce) || isBlank(encrypt))
        {
            return null;
        }
        String[] parts = { token, timestamp, nonce, encrypt };
        Arrays.sort(parts);
        StringBuilder joined = new StringBuilder(token.length() + timestamp.length() + nonce.length() + encrypt.length());
        for (String part : parts)
        {
            joined.append(part);
        }
        try
        {
            byte[] digest = MessageDigest.getInstance("SHA-1")
                    .digest(joined.toString().getBytes(StandardCharsets.UTF_8));
            char[] out = new char[digest.length * 2];
            for (int i = 0; i < digest.length; i++)
            {
                int v = digest[i] & 0xFF;
                out[i * 2] = HEX[v >>> 4];
                out[i * 2 + 1] = HEX[v & 0x0F];
            }
            return new String(out);
        }
        catch (NoSuchAlgorithmException e)
        {
            throw new IllegalStateException("JDK 必须提供 SHA-1 算法", e);
        }
    }

    /** 恒定时间比对请求签名与本地重算签名。 */
    public static boolean verify(String expected, String token, String timestamp, String nonce, String encrypt)
    {
        if (expected == null || expected.length() != SIGNATURE_LENGTH)
        {
            return false;
        }
        String actual = sign(token, timestamp, nonce, encrypt);
        if (actual == null)
        {
            return false;
        }
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII),
                actual.getBytes(StandardCharsets.US_ASCII));
    }

    private static boolean isBlank(String s)
    {
        return s == null || s.isEmpty();
    }
}
