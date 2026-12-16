package com.bory.gad.visitor.support;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.security.CredentialCipher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * 访客敏感字段加解密、摘要与通行凭证签名（GAD-05 05.1 D04 / 05.7）。
 *
 * <p>密钥复用平台集成凭据密钥 {@code bory.dataproc.credential-key}（AES-256 的 Base64 原串）：
 * · 证件号/手机号密文：委托 {@link CredentialCipher}（ENC: 前缀，AES-256-GCM）；
 * · doc_no_hash / mobile_hash：HMAC-SHA256，HMAC 密钥由主密钥按上下文派生（SHA-256(context + key)），
 *   不落明文、不可逆推；salt_ver 变更只影响新摘要，不重算历史；
 * · 通行凭证离线自证签名：HMAC-SHA256 同源派生（PASS 上下文）。
 *
 * <p>密钥缺失时任何加解密/摘要调用直接失败（ServiceException），不退化成明文或空摘要。
 */
@Component
public class VisitorIdentityCrypto {

    private static final String DOC_HASH_CONTEXT = "GAD-VISITOR-DOC-HASH:";

    private static final String MOBILE_HASH_CONTEXT = "GAD-VISITOR-MOBILE-HASH:";

    private static final String PASS_SIGN_CONTEXT = "GAD-VISITOR-PASS:";

    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final CredentialCipher credentialCipher;

    private final String keyMaterial;

    public VisitorIdentityCrypto(CredentialCipher credentialCipher,
                                 @Value("${bory.dataproc.credential-key:}") String base64Key) {
        this.credentialCipher = credentialCipher;
        this.keyMaterial = base64Key == null ? "" : base64Key.trim();
    }

    // ------------------------------------------------------------ 加解密

    public String encryptSecret(String plain) {
        if (!StringUtils.hasText(plain)) {
            return null;
        }
        return credentialCipher.encrypt(plain.trim());
    }

    public String decryptSecret(String stored) {
        if (!StringUtils.hasText(stored)) {
            return null;
        }
        return credentialCipher.decryptCompat(stored);
    }

    /** 回填编辑：值等于掩码时视为未修改，返回 null 让调用方保留库中原值。 */
    public boolean isMaskedInput(String value) {
        return StringUtils.hasText(value) && (CredentialCipher.MASK.equals(value.trim()) || credentialCipher.isMasked(value));
    }

    // ------------------------------------------------------------ 摘要

    public String normalizeDocNo(String docNo) {
        if (docNo == null) {
            return null;
        }
        return docNo.trim().replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    public String normalizeMobile(String mobile) {
        if (mobile == null) {
            return null;
        }
        return mobile.trim().replaceAll("[\\s-]", "");
    }

    /** 证件摘要：HMAC-SHA256(docType + '|' + 归一化证件号)，十六进制小写 64 位。 */
    public String hashDoc(String docType, String docNo) {
        String normalized = normalizeDocNo(docNo);
        if (!StringUtils.hasText(docType) || !StringUtils.hasText(normalized)) {
            throw new ServiceException("证件类型与证件号不能为空");
        }
        return hmacHex(DOC_HASH_CONTEXT, docType.trim().toUpperCase(Locale.ROOT) + "|" + normalized);
    }

    /** 手机号摘要：HMAC-SHA256(归一化手机号)。 */
    public String hashMobile(String mobile) {
        String normalized = normalizeMobile(mobile);
        if (!StringUtils.hasText(normalized)) {
            throw new ServiceException("手机号不能为空");
        }
        return hmacHex(MOBILE_HASH_CONTEXT, normalized);
    }

    // ------------------------------------------------------------ 掩码

    public String maskDoc(String docNo) {
        if (!StringUtils.hasText(docNo)) {
            return null;
        }
        String normalized = normalizeDocNo(docNo);
        int len = normalized.length();
        if (len <= 4) {
            return "*".repeat(len);
        }
        if (len <= 8) {
            return normalized.charAt(0) + "*".repeat(len - 3) + normalized.substring(len - 2);
        }
        return normalized.substring(0, 3) + "*".repeat(len - 7) + normalized.substring(len - 4);
    }

    public String maskMobile(String mobile) {
        if (!StringUtils.hasText(mobile)) {
            return null;
        }
        String normalized = normalizeMobile(mobile);
        int len = normalized.length();
        if (len <= 4) {
            return "*".repeat(len);
        }
        if (len <= 8) {
            return normalized.charAt(0) + "*".repeat(len - 3) + normalized.substring(len - 2);
        }
        return normalized.substring(0, 3) + "****" + normalized.substring(len - 4);
    }

    // ------------------------------------------------------------ 通行凭证签名

    public String signPassPayload(String payload) {
        if (!StringUtils.hasText(payload)) {
            throw new ServiceException("通行凭证载荷不能为空");
        }
        return hmacHex(PASS_SIGN_CONTEXT, payload);
    }

    public boolean verifyPassSignature(String payload, String signature) {
        if (!StringUtils.hasText(payload) || !StringUtils.hasText(signature)) {
            return false;
        }
        String expected = signPassPayload(payload);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                signature.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
    }

    // ------------------------------------------------------------ 内部

    private String hmacHex(String context, String data) {
        if (!StringUtils.hasText(keyMaterial)) {
            throw new ServiceException("访客证件加密密钥未配置（bory.dataproc.credential-key）");
        }
        try {
            byte[] derived = MessageDigest.getInstance("SHA-256")
                    .digest((context + keyMaterial).getBytes(StandardCharsets.UTF_8));
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(derived, HMAC_ALGORITHM));
            byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(raw.length * 2);
            for (byte b : raw) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16));
                hex.append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException("访客摘要/签名计算失败", e);
        }
    }
}
