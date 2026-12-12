package com.bory.common.utils.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;

/**
 * 外部集成凭据加解密组件（数据源密码、泛微 refreshToken、应用 Secret 共用）
 * <p>
 * 沿用 {@link BankAccountCipher} 的 AES-256-GCM 口径：随机 12 字节 IV 前置，
 * 密文带 128 位认证标签，整包 Base64 后以 {@value #CIPHER_PREFIX} 前缀落库。
 * 与银行账号不同的是这里目标是 VARCHAR 列且值可能包含空格等任意字符，
 * 因此不做 normalize，只做「字符串 → 带前缀密文字符串」的往返。
 * </p>
 * <p>
 * <b>双读单写</b>：{@link #decryptCompat(String)} 对无 {@value #CIPHER_PREFIX} 前缀的
 * 存量明文原样返回（迁移窗口内连接/签名不中断），写路径一律走
 * {@link #encrypt(String)} 落密文；存量行迁移完成后读路径只剩密文分支。
 * </p>
 * <p>
 * 密钥来自 bory.dataproc.credential-key（Base64 编码的 32 字节）。留空时不阻断应用启动，
 * 只有真正加密时才抛业务异常——同 BankAccountCipher 的部署友好口径。
 * </p>
 *
 * @author bory
 * @date 2026-12-29
 */
@Component
public class CredentialCipher
{
    /** 密文列的值前缀：有前缀按密文解密，无前缀视为存量明文（双读兼容标记） */
    public static final String CIPHER_PREFIX = "ENC:";

    /** 掩码值：查询出参里凭据被替换成它，长度不泄漏 */
    public static final String MASK = "******";

    /** AES 变换：GCM 模式自带完整性校验 */
    private static final String AES_TRANSFORMATION = "AES/GCM/NoPadding";

    /** AES-256 密钥字节数 */
    private static final int AES_KEY_BYTES = 32;

    /** GCM 推荐 IV 长度（NIST SP 800-38D） */
    private static final int GCM_IV_BYTES = 12;

    /** GCM 认证标签位数 */
    private static final int GCM_TAG_BITS = 128;

    /** AES 密钥；未配置时为 null */
    private final SecretKeySpec aesKey;

    private final SecureRandom secureRandom = new SecureRandom();

    public CredentialCipher(@Value("${bory.dataproc.credential-key:}") String base64Key)
    {
        if (StringUtils.isBlank(base64Key))
        {
            this.aesKey = null;
            return;
        }
        byte[] keyBytes;
        try
        {
            keyBytes = Base64.getDecoder().decode(base64Key.trim());
        }
        catch (IllegalArgumentException e)
        {
            throw new IllegalStateException("集成凭据密钥 bory.dataproc.credential-key 不是合法的 Base64", e);
        }
        if (keyBytes.length != AES_KEY_BYTES)
        {
            throw new IllegalStateException("集成凭据密钥 bory.dataproc.credential-key 必须是 32 字节（AES-256）");
        }
        this.aesKey = new SecretKeySpec(keyBytes, "AES");
    }

    /**
     * 加密凭据明文为落库值（ENC: + Base64(IV || 密文 || 认证标签)）。
     * 已是带前缀密文（如更新时回填库中原值）或空值时原样返回，避免二次加密。
     *
     * @param plain 凭据明文
     * @return 密文落库值
     */
    public String encrypt(String plain)
    {
        if (StringUtils.isEmpty(plain) || isWrapped(plain))
        {
            return plain;
        }
        requireKey();
        try
        {
            byte[] iv = new byte[GCM_IV_BYTES];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(AES_TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] payload = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, payload, 0, iv.length);
            System.arraycopy(encrypted, 0, payload, iv.length, encrypted.length);
            return CIPHER_PREFIX + Base64.getEncoder().encodeToString(payload);
        }
        catch (GeneralSecurityException e)
        {
            throw new ServiceException("集成凭据加密失败，请检查加密密钥配置");
        }
    }

    /**
     * 读取兼容解密：密文（{@value #CIPHER_PREFIX} 前缀）解密返回明文；
     * 无前言的存量明文原样返回，让迁移过渡期不中断取数与签名。
     *
     * @param stored 库中原始值
     * @return 凭据明文
     */
    public String decryptCompat(String stored)
    {
        if (StringUtils.isEmpty(stored) || !isWrapped(stored))
        {
            return stored;
        }
        requireKey();
        byte[] payload;
        try
        {
            payload = Base64.getDecoder().decode(stored.substring(CIPHER_PREFIX.length()));
        }
        catch (IllegalArgumentException e)
        {
            throw new ServiceException("集成凭据密文格式不正确");
        }
        if (payload.length <= GCM_IV_BYTES)
        {
            throw new ServiceException("集成凭据密文格式不正确");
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
            throw new ServiceException("集成凭据无法解密，加密密钥可能已变更");
        }
        catch (GeneralSecurityException e)
        {
            throw new ServiceException("集成凭据解密失败");
        }
    }

    /** 是否为带前缀的密文落库值 */
    public boolean isWrapped(String value)
    {
        return value != null && value.startsWith(CIPHER_PREFIX);
    }

    /**
     * 查询出参用的脱敏值：先按双读口径还原明文，再整体打星（不泄漏长度与前缀），
     * 空值原样返回。
     */
    public String mask(String stored)
    {
        String plain = decryptCompat(stored);
        return StringUtils.isBlank(plain) ? plain : MASK;
    }

    /** 是否为掩码回写值（全星号），服务层据此判定「未修改」从而保留库中原值 */
    public boolean isMasked(String value)
    {
        return StringUtils.isNotEmpty(value) && value.chars().allMatch(c -> c == '*');
    }

    private void requireKey()
    {
        if (aesKey == null)
        {
            throw new ServiceException("集成凭据加密密钥未配置（bory.dataproc.credential-key）");
        }
    }
}
