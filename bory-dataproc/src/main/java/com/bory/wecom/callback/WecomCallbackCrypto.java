package com.bory.wecom.callback;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * 企业微信回调消息加解密（纯 JDK，零第三方依赖）。
 *
 * <p>官方规格：https://developer.work.weixin.qq.com/document/path/90968
 * <pre>
 * EncodingAESKey : 43 位 [A-Za-z0-9]，AESKey = Base64_Decode(EncodingAESKey + "=")，32 字节
 * AES            : AES-256-CBC，PKCS#7 填充至 32 字节倍数（注意：不是 JDK 的 PKCS5Padding，
 *                  JDK 只接受 1..16 的填充值，而官方向量的填充值可达 32，故用 NoPadding + 手工填充）
 * IV             : AESKey 前 16 字节
 * rand_msg       : random(16B) + msg_len(4B, 网络字节序) + msg(UTF-8) + receiveId(UTF-8)
 * msg_encrypt    : Base64_Encode(AES_Encrypt(rand_msg))
 * msg_signature  : sha1(sort(token, timestamp, nonce, msg_encrypt))
 * </pre>
 *
 * <p>receiveId 的语义随场景变化：企业自建应用回调为 corpid，第三方事件为 suiteid，
 * 个人主体第三方应用/自建智能机器人为空字符串。解密后必须恒定时间比对尾部 receiveId。
 *
 * <p>本类实例持有 token 与 AESKey，建议每请求构造、用完即弃（不进缓存、不进日志），
 * 便于凭据轮换即时生效并缩短密钥在堆上的存活时间。
 *
 * @author bory
 */
public final class WecomCallbackCrypto
{
    private static final int AES_KEY_LENGTH = 32;
    private static final int IV_LENGTH = 16;
    private static final int RANDOM_LENGTH = 16;
    private static final int LENGTH_FIELD = 4;
    private static final int HEADER_LENGTH = RANDOM_LENGTH + LENGTH_FIELD;
    private static final int BLOCK_SIZE = 16;
    /** 企业微信 PKCS#7 填充块为 32 字节（官方 Java/C++ 库同为 32） */
    private static final int PAD_BLOCK_SIZE = 32;
    private static final int MAX_ENCODING_AES_KEY_LENGTH = 43;
    private static final int MAX_TOKEN_LENGTH = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final String token;
    private final SecretKeySpec aesKey;
    private final IvParameterSpec iv;
    private final byte[] expectedReceiveId;

    public WecomCallbackCrypto(String token, String encodingAesKey, String receiveId)
    {
        if (token == null || token.isEmpty() || token.length() > MAX_TOKEN_LENGTH)
        {
            throw new WecomCallbackException("INVALID_TOKEN", "企业微信回调 Token 未配置或长度超过 32");
        }
        byte[] key = decodeAesKey(encodingAesKey);
        this.token = token;
        this.aesKey = new SecretKeySpec(key, "AES");
        this.iv = new IvParameterSpec(key, 0, IV_LENGTH);
        this.expectedReceiveId = (receiveId == null ? "" : receiveId).getBytes(StandardCharsets.UTF_8);
    }

    /** 按官方公式把 43 位 EncodingAESKey 解码为 32 字节 AESKey。 */
    public static byte[] decodeAesKey(String encodingAesKey)
    {
        if (encodingAesKey == null || encodingAesKey.length() != MAX_ENCODING_AES_KEY_LENGTH)
        {
            throw new WecomCallbackException("INVALID_AES_KEY", "EncodingAESKey 必须为 43 位");
        }
        for (int i = 0; i < encodingAesKey.length(); i++)
        {
            char c = encodingAesKey.charAt(i);
            boolean legal = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9');
            if (!legal)
            {
                throw new WecomCallbackException("INVALID_AES_KEY", "EncodingAESKey 含非法字符");
            }
        }
        try
        {
            byte[] key = Base64.getDecoder().decode(encodingAesKey + "=");
            if (key.length != AES_KEY_LENGTH)
            {
                throw new WecomCallbackException("INVALID_AES_KEY", "AESKey 长度必须为 32 字节");
            }
            return key;
        }
        catch (IllegalArgumentException e)
        {
            throw new WecomCallbackException("INVALID_AES_KEY", "EncodingAESKey Base64 解码失败", e);
        }
    }

    /**
     * GET 验证 URL 有效性：验签 → 解密 echostr。
     *
     * @return 明文 echostr，必须原样作为响应体返回（无引号、无 BOM、无换行）
     */
    public String verifyUrl(String msgSignature, String timestamp, String nonce, String echostr)
    {
        verifySignature(msgSignature, timestamp, nonce, echostr);
        return decryptEnvelope(echostr);
    }

    /**
     * POST 接收业务回调：验签 → 解密，返回明文消息 XML（或其它业务明文）。
     */
    public String decrypt(String msgSignature, String timestamp, String nonce, String encrypt)
    {
        verifySignature(msgSignature, timestamp, nonce, encrypt);
        return decryptEnvelope(encrypt);
    }

    /** 仅验签，不解密；用于调用方在解密前先落审计或做重放防护。 */
    public void verifySignature(String msgSignature, String timestamp, String nonce, String encrypt)
    {
        if (!WecomCallbackSignature.verify(msgSignature, token, timestamp, nonce, encrypt))
        {
            throw new WecomCallbackException("SIGNATURE_MISMATCH", "企业微信回调签名校验失败");
        }
    }

    /** 仅解密并校验 msg_len 与 receiveId；调用方必须已通过签名校验。 */
    public String decryptEnvelope(String encrypt)
    {
        byte[] cipher;
        try
        {
            cipher = Base64.getDecoder().decode(encrypt);
        }
        catch (IllegalArgumentException | NullPointerException e)
        {
            throw new WecomCallbackException("BAD_CIPHERTEXT", "回调密文不是合法 Base64", e);
        }
        if (cipher.length < PAD_BLOCK_SIZE || cipher.length % BLOCK_SIZE != 0)
        {
            throw new WecomCallbackException("BAD_CIPHERTEXT", "回调密文长度不合法");
        }
        byte[] plain;
        try
        {
            Cipher dec = Cipher.getInstance("AES/CBC/NoPadding");
            dec.init(Cipher.DECRYPT_MODE, aesKey, iv);
            plain = pkcs7Unpad(dec.doFinal(cipher));
        }
        catch (WecomCallbackException e)
        {
            throw e;
        }
        catch (Exception e)
        {
            throw new WecomCallbackException("DECRYPT_FAILED", "回调消息解密失败", e);
        }
        if (plain.length < HEADER_LENGTH)
        {
            throw new WecomCallbackException("BAD_PLAINTEXT", "解密结果缺少长度字段");
        }
        int msgLen = ((plain[RANDOM_LENGTH] & 0xFF) << 24)
                | ((plain[RANDOM_LENGTH + 1] & 0xFF) << 16)
                | ((plain[RANDOM_LENGTH + 2] & 0xFF) << 8)
                | (plain[RANDOM_LENGTH + 3] & 0xFF);
        if (msgLen < 0 || msgLen > plain.length - HEADER_LENGTH)
        {
            throw new WecomCallbackException("BAD_PLAINTEXT", "回调消息长度字段越界");
        }
        byte[] actualReceiveId = Arrays.copyOfRange(plain, HEADER_LENGTH + msgLen, plain.length);
        if (!MessageDigest.isEqual(actualReceiveId, expectedReceiveId))
        {
            throw new WecomCallbackException("RECEIVE_ID_MISMATCH", "回调消息接收方标识不匹配");
        }
        return new String(plain, HEADER_LENGTH, msgLen, StandardCharsets.UTF_8);
    }

    /** 加密明文消息体（用于被动回复）。
     *
     * @return Base64 密文 msg_encrypt
     */
    public String encrypt(String plainText)
    {
        byte[] msg = (plainText == null ? "" : plainText).getBytes(StandardCharsets.UTF_8);
        byte[] randMsg = new byte[HEADER_LENGTH + msg.length + expectedReceiveId.length];
        byte[] randomPrefix = new byte[RANDOM_LENGTH];
        RANDOM.nextBytes(randomPrefix);
        System.arraycopy(randomPrefix, 0, randMsg, 0, RANDOM_LENGTH);
        randMsg[RANDOM_LENGTH] = (byte) (msg.length >>> 24);
        randMsg[RANDOM_LENGTH + 1] = (byte) (msg.length >>> 16);
        randMsg[RANDOM_LENGTH + 2] = (byte) (msg.length >>> 8);
        randMsg[RANDOM_LENGTH + 3] = (byte) msg.length;
        System.arraycopy(msg, 0, randMsg, HEADER_LENGTH, msg.length);
        System.arraycopy(expectedReceiveId, 0, randMsg, HEADER_LENGTH + msg.length, expectedReceiveId.length);
        try
        {
            Cipher enc = Cipher.getInstance("AES/CBC/NoPadding");
            enc.init(Cipher.ENCRYPT_MODE, aesKey, iv);
            return Base64.getEncoder().encodeToString(enc.doFinal(pkcs7Pad(randMsg)));
        }
        catch (Exception e)
        {
            throw new WecomCallbackException("ENCRYPT_FAILED", "被动回复加密失败", e);
        }
    }

    /** 企业微信 PKCS#7 填充：对齐到 32 字节倍数，填充值 1..32。 */
    private static byte[] pkcs7Pad(byte[] raw)
    {
        int pad = PAD_BLOCK_SIZE - (raw.length % PAD_BLOCK_SIZE);
        byte[] padded = Arrays.copyOf(raw, raw.length + pad);
        Arrays.fill(padded, raw.length, padded.length, (byte) pad);
        return padded;
    }

    /** 校验并剥离 32 字节块 PKCS#7 填充（恒定时间校验填充字节）。 */
    private static byte[] pkcs7Unpad(byte[] padded)
    {
        if (padded.length == 0 || padded.length % PAD_BLOCK_SIZE != 0)
        {
            throw new WecomCallbackException("DECRYPT_FAILED", "回调消息填充长度不合法");
        }
        int pad = padded[padded.length - 1] & 0xFF;
        if (pad < 1 || pad > PAD_BLOCK_SIZE || pad > padded.length)
        {
            throw new WecomCallbackException("DECRYPT_FAILED", "回调消息填充值不合法");
        }
        int diff = 0;
        for (int i = padded.length - pad; i < padded.length; i++)
        {
            diff |= (padded[i] & 0xFF) ^ pad;
        }
        if (diff != 0)
        {
            throw new WecomCallbackException("DECRYPT_FAILED", "回调消息填充字节不一致");
        }
        return Arrays.copyOf(padded, padded.length - pad);
    }

    /**
     * 构造被动响应 XML 包：
     * {@code <xml><Encrypt>...</Encrypt><MsgSignature>...</MsgSignature><TimeStamp>...</TimeStamp><Nonce>...</Nonce></xml>}
     */
    public String encryptReply(String plainXml, String timestamp, String nonce)
    {
        String cipher = encrypt(plainXml);
        String signature = WecomCallbackSignature.sign(token, timestamp, nonce, cipher);
        if (signature == null)
        {
            throw new WecomCallbackException("INVALID_REPLY_PARAMS", "被动回复缺少 timestamp 或 nonce");
        }
        return WecomCallbackEnvelope.passiveReplyXml(cipher, signature, timestamp, nonce);
    }
}
