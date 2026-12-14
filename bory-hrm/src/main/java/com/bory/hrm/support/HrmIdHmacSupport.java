package com.bory.hrm.support;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.bory.common.exception.ServiceException;

/**
 * 证件号 HMAC 支撑（spec §5.3）。
 * <p>
 * (company_id, id_no_hmac) 唯一防重的前提是同一证件号总得到同一摘要——密钥必须稳定，
 * 经配置项 {@code bory.hrm.id-hmac.secret}（application.yml / 环境变量）注入。
 * 未配置密钥时拒绝任何带证件号的写入（fail-closed），不落明文兜底。
 * 本类不记录、不回显任何密钥或摘要内容。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Component
public class HrmIdHmacSupport
{
    private final String secret;

    public HrmIdHmacSupport(@Value("${bory.hrm.id-hmac.secret:}") String secret)
    {
        this.secret = secret == null ? "" : secret.trim();
    }

    /**
     * 计算证件号 HMAC-SHA256 十六进制摘要。
     *
     * @param idNo 证件号原文
     * @return 64 位十六进制摘要；idNo 为空返回 null
     */
    public String hmacOrNull(String idNo)
    {
        if (idNo == null || idNo.isBlank())
        {
            return null;
        }
        if (secret.isEmpty())
        {
            throw new ServiceException("未配置证件HMAC密钥（bory.hrm.id-hmac.secret），禁止写入证件号");
        }
        try
        {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] out = mac.doFinal(idNo.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(64);
            for (byte b : out)
            {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        }
        catch (GeneralSecurityException e)
        {
            throw new ServiceException("证件HMAC计算失败");
        }
    }
}
