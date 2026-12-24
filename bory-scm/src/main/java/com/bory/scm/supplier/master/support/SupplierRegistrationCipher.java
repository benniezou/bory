package com.bory.scm.supplier.master.support;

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
 * 供应商注册编号加密与 HMAC 摘要组件。
 * <p>
 * 复用供应商现有 AES-256 密钥配置（bory.supplier.bank-account-key），使用独立 HMAC 标签，
 * 密文以 Base64 文本入库，避免在日志、接口和快照中暴露注册编号明文。
 * </p>
 */
@Component
public class SupplierRegistrationCipher
{
    private static final String AES_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final int AES_KEY_BYTES = 32;
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final byte[] HMAC_LABEL = "scm-supplier-registration-hmac".getBytes(StandardCharsets.UTF_8);

    private final SecretKeySpec aesKey;
    private final byte[] hmacKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public SupplierRegistrationCipher(
            @Value("${bory.scm.registration-key:${bory.supplier.bank-account-key:}}") String base64Key)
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
            throw new IllegalStateException("供应商注册编号密钥不是合法的 Base64", e);
        }
        if (keyBytes.length != AES_KEY_BYTES)
        {
            throw new IllegalStateException("供应商注册编号密钥必须是 32 字节（AES-256）");
        }
        this.aesKey = new SecretKeySpec(keyBytes, "AES");
        this.hmacKey = deriveHmacKey(keyBytes);
    }

    public String encrypt(String plain)
    {
        requireKey();
        String normalized = normalize(plain);
        if (StringUtils.isEmpty(normalized))
        {
            throw new ServiceException("注册编号不能为空");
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
            return Base64.getEncoder().encodeToString(payload);
        }
        catch (GeneralSecurityException e)
        {
            throw new ServiceException("注册编号加密失败，请检查加密密钥配置");
        }
    }

    public String decrypt(String ciphertext)
    {
        requireKey();
        if (StringUtils.isBlank(ciphertext))
        {
            throw new ServiceException("注册编号密文不能为空");
        }
        try
        {
            byte[] payload = Base64.getDecoder().decode(ciphertext);
            if (payload.length <= GCM_IV_BYTES)
            {
                throw new ServiceException("注册编号密文格式不正确");
            }
            Cipher cipher = Cipher.getInstance(AES_TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_BITS, payload, 0, GCM_IV_BYTES));
            byte[] plain = cipher.doFinal(payload, GCM_IV_BYTES, payload.length - GCM_IV_BYTES);
            return new String(plain, StandardCharsets.UTF_8);
        }
        catch (AEADBadTagException e)
        {
            throw new ServiceException("注册编号密文无法解密，加密密钥可能已变更");
        }
        catch (IllegalArgumentException | GeneralSecurityException e)
        {
            throw new ServiceException("注册编号解密失败");
        }
    }

    public String hash(String plain)
    {
        if (hmacKey == null)
        {
            throw new ServiceException("供应商注册编号加密密钥未配置");
        }
        String normalized = normalize(plain);
        if (StringUtils.isEmpty(normalized))
        {
            throw new ServiceException("注册编号不能为空");
        }
        try
        {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(hmacKey, HMAC_ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(normalized.getBytes(StandardCharsets.UTF_8)));
        }
        catch (GeneralSecurityException e)
        {
            throw new ServiceException("注册编号摘要计算失败");
        }
    }

    /** 去空白并统一大写，避免同一编号因格式差异重复建档 */
    public String normalize(String plain)
    {
        return plain == null ? null : plain.replaceAll("[\\s-]", "").toUpperCase();
    }

    private void requireKey()
    {
        if (aesKey == null)
        {
            throw new ServiceException("供应商注册编号加密密钥未配置（bory.scm.registration-key）");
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
