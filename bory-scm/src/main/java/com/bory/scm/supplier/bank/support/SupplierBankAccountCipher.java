package com.bory.scm.supplier.bank.support;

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
 * SCM 供应商银行账号加密、脱敏与 HMAC 摘要组件。
 */
@Component
public class SupplierBankAccountCipher
{
    private static final String AES_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final int AES_KEY_BYTES = 32;
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final int MIN_ACCOUNT_NO_LENGTH = 6;
    private static final int MAX_ACCOUNT_NO_LENGTH = 64;
    private static final String KEY_VERSION = "V1";
    private static final byte[] HMAC_LABEL = "scm-supplier-bank-account-hmac".getBytes(StandardCharsets.UTF_8);

    private final SecretKeySpec aesKey;
    private final byte[] hmacKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public SupplierBankAccountCipher(
            @Value("${bory.scm.bank-account-key:${bory.supplier.bank-account-key:}}") String base64Key)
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
            throw new IllegalStateException("供应商银行账号密钥不是合法的 Base64", e);
        }
        if (keyBytes.length != AES_KEY_BYTES)
        {
            throw new IllegalStateException("供应商银行账号密钥必须是 32 字节（AES-256）");
        }
        this.aesKey = new SecretKeySpec(keyBytes, "AES");
        this.hmacKey = deriveHmacKey(keyBytes);
    }

    public SealedAccountNo seal(String accountNo)
    {
        requireKey();
        String normalized = requireNormalized(accountNo);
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
            String encryptedText = Base64.getEncoder().encodeToString(payload);
            String masked = "****" + normalized.substring(normalized.length() - 4);
            return new SealedAccountNo(encryptedText, masked, hmac(normalized), KEY_VERSION);
        }
        catch (GeneralSecurityException e)
        {
            throw new ServiceException("银行账号加密失败，请检查加密密钥配置");
        }
    }

    public String decrypt(String ciphertext)
    {
        requireKey();
        if (StringUtils.isBlank(ciphertext))
        {
            throw new ServiceException("银行账号密文不能为空");
        }
        try
        {
            byte[] payload = Base64.getDecoder().decode(ciphertext);
            if (payload.length <= GCM_IV_BYTES)
            {
                throw new ServiceException("银行账号密文格式不正确");
            }
            Cipher cipher = Cipher.getInstance(AES_TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_BITS, payload, 0, GCM_IV_BYTES));
            byte[] plain = cipher.doFinal(payload, GCM_IV_BYTES, payload.length - GCM_IV_BYTES);
            return new String(plain, StandardCharsets.UTF_8);
        }
        catch (AEADBadTagException e)
        {
            throw new ServiceException("银行账号密文无法解密，加密密钥可能已变更");
        }
        catch (IllegalArgumentException | GeneralSecurityException e)
        {
            throw new ServiceException("银行账号解密失败");
        }
    }

    public String hmac(String accountNo)
    {
        if (hmacKey == null)
        {
            throw new ServiceException("供应商银行账号加密密钥未配置（bory.scm.bank-account-key）");
        }
        String normalized = requireNormalized(accountNo);
        try
        {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(hmacKey, HMAC_ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(normalized.getBytes(StandardCharsets.UTF_8)));
        }
        catch (GeneralSecurityException e)
        {
            throw new ServiceException("银行账号摘要计算失败");
        }
    }

    public String normalize(String accountNo)
    {
        return accountNo == null ? null : accountNo.replaceAll("[\\s-]", "").toUpperCase();
    }

    private String requireNormalized(String accountNo)
    {
        String normalized = normalize(accountNo);
        if (normalized == null || normalized.length() < MIN_ACCOUNT_NO_LENGTH
                || normalized.length() > MAX_ACCOUNT_NO_LENGTH)
        {
            throw new ServiceException("银行账号格式不正确");
        }
        return normalized;
    }

    private void requireKey()
    {
        if (aesKey == null)
        {
            throw new ServiceException("供应商银行账号加密密钥未配置（bory.scm.bank-account-key）");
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

    public record SealedAccountNo(String encrypted, String masked, String hmac, String keyVersion)
    {
    }
}
