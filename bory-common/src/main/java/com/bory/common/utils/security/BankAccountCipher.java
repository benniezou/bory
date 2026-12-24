package com.bory.common.utils.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;

/**
 * 银行账号加解密组件（供应商、客户共用）
 * <p>
 * 库表只允许存密文：*_account_ciphertext 存 AES-256-GCM 密文（前 12 字节是随机 IV，
 * 其后是密文 + 128 位认证标签），*_account_hash 存 HMAC-SHA256 十六进制指纹用于重复校验，
 * *_account_last4 存末四位用于页面识别。三者都不存明文哈希，指纹密钥由 AES 密钥派生
 * （SHA-256(key || 用途标签)），换 AES 密钥会同时让指纹失效——这是有意的：
 * 指纹与密文必须同源，否则换钥后重复账号检测会漏。
 * </p>
 * <p>
 * 密钥来自 bory.supplier.bank-account-key（Base64 编码的 32 字节），供应商与客户共用同一把钥，
 * 因此历史供应商账号指纹不会因组件上移而失效。留空时不阻断应用启动，
 * 只有真正读写银行账户时才抛业务异常，避免没用到该功能的部署被一个配置项卡住。
 * </p>
 *
 * @author bory
 * @date 2026-11-28
 */
@Component
public class BankAccountCipher
{
    /** AES 变换：GCM 模式自带完整性校验，不需要再做一次 HMAC 校验密文 */
    private static final String AES_TRANSFORMATION = "AES/GCM/NoPadding";

    /** 账号指纹算法 */
    private static final String HMAC_ALGORITHM = "HmacSHA256";

    /** AES-256 密钥字节数 */
    private static final int AES_KEY_BYTES = 32;

    /** GCM 推荐 IV 长度（NIST SP 800-38D） */
    private static final int GCM_IV_BYTES = 12;

    /** GCM 认证标签位数 */
    private static final int GCM_TAG_BITS = 128;

    /**
     * 指纹密钥的用途标签，保证与直接拿 AES 密钥做 HMAC 不具备可替换性。
     * 值沿用供应商模块上线时的口径，历史 bank_account_hash 才能继续命中。
     */
    private static final byte[] HMAC_LABEL = "supplier-bank-account-hmac".getBytes(StandardCharsets.UTF_8);

    /** AES 密钥；未配置时为 null */
    private final SecretKeySpec aesKey;

    /** HMAC 指纹密钥，由 AES 密钥派生 */
    private final byte[] hmacKey;

    private final SecureRandom secureRandom = new SecureRandom();

    public BankAccountCipher(@Value("${bory.supplier.bank-account-key:}") String base64Key)
    {
        if (StringUtils.isBlank(base64Key))
        {
            this.aesKey = null;
            this.hmacKey = null;
            return;
        }
        byte[] keyBytes;
        try
        {
            keyBytes = Base64.getDecoder().decode(base64Key.trim());
        }
        catch (IllegalArgumentException e)
        {
            throw new IllegalStateException("银行账号密钥 bory.supplier.bank-account-key 不是合法的 Base64", e);
        }
        if (keyBytes.length != AES_KEY_BYTES)
        {
            throw new IllegalStateException("银行账号密钥 bory.supplier.bank-account-key 必须是 32 字节（AES-256）");
        }
        this.aesKey = new SecretKeySpec(keyBytes, "AES");
        this.hmacKey = deriveHmacKey(keyBytes);
    }

    /**
     * 加密账号明文
     *
     * @param accountNo 账号明文（允许带空格/连字符，落库前去噪）
     * @return IV || 密文 || 认证标签
     */
    public byte[] encrypt(String accountNo)
    {
        requireKey();
        String normalized = normalize(accountNo);
        if (StringUtils.isEmpty(normalized))
        {
            throw new ServiceException("银行账号不能为空");
        }
        try
        {
            byte[] iv = new byte[GCM_IV_BYTES];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(AES_TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(normalized.getBytes(StandardCharsets.UTF_8));
            byte[] payload = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, payload, 0, iv.length);
            System.arraycopy(encrypted, 0, payload, iv.length, encrypted.length);
            return payload;
        }
        catch (GeneralSecurityException e)
        {
            throw new ServiceException("银行账号加密失败，请检查加密密钥配置");
        }
    }

    /**
     * 解密账号密文（仅限服务端内部使用，接口不暴露完整账号）
     *
     * @param payload IV || 密文 || 认证标签
     * @return 账号明文
     */
    public String decrypt(byte[] payload)
    {
        requireKey();
        if (payload == null || payload.length <= GCM_IV_BYTES)
        {
            throw new ServiceException("银行账号密文格式不正确");
        }
        try
        {
            Cipher cipher = Cipher.getInstance(AES_TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_BITS, payload, 0, GCM_IV_BYTES));
            byte[] plain = cipher.doFinal(payload, GCM_IV_BYTES, payload.length - GCM_IV_BYTES);
            return new String(plain, StandardCharsets.UTF_8);
        }
        catch (AEADBadTagException e)
        {
            throw new ServiceException("银行账号密文无法解密，加密密钥可能已变更");
        }
        catch (GeneralSecurityException e)
        {
            throw new ServiceException("银行账号解密失败");
        }
    }

    /**
     * 账号末四位（不足四位时原样返回）
     */
    public String last4(String accountNo)
    {
        String normalized = normalize(accountNo);
        if (StringUtils.isEmpty(normalized))
        {
            throw new ServiceException("银行账号不能为空");
        }
        return normalized.length() <= 4 ? normalized : normalized.substring(normalized.length() - 4);
    }

    /**
     * 账号 HMAC-SHA256 指纹（小写十六进制，长度 64）
     */
    public String hash(String accountNo)
    {
        if (hmacKey == null)
        {
            throw new ServiceException("银行账号加密密钥未配置（bory.supplier.bank-account-key）");
        }
        String normalized = normalize(accountNo);
        if (StringUtils.isEmpty(normalized))
        {
            throw new ServiceException("银行账号不能为空");
        }
        try
        {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(hmacKey, HMAC_ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(normalized.getBytes(StandardCharsets.UTF_8)));
        }
        catch (GeneralSecurityException e)
        {
            throw new ServiceException("银行账号指纹计算失败");
        }
    }

    /** 账号去噪：去掉空格、连字符与首尾空白，其余字符原样保留 */
    public String normalize(String accountNo)
    {
        return accountNo == null ? null : accountNo.replaceAll("[\\s-]", "");
    }

    private void requireKey()
    {
        if (aesKey == null)
        {
            throw new ServiceException("银行账号加密密钥未配置（bory.supplier.bank-account-key）");
        }
    }

    private byte[] deriveHmacKey(byte[] keyBytes)
    {
        try
        {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(keyBytes);
            digest.update(HMAC_LABEL);
            return digest.digest();
        }
        catch (GeneralSecurityException e)
        {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }
}
