package com.bory.scm.supplier.support;

import com.bory.common.utils.StringUtils;
import com.bory.scm.supplier.domain.SupplierContact;

/**
 * 供应商联系人敏感信息掩码工具
 * <p>
 * 列表/详情默认返回掩码后的手机号与邮箱，明文需独立权限 supplier:contact:unmask
 * 并在控制器留明文查看审计；掩码值可重复调用（保持幂等），避免二次脱敏变形。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
public final class SupplierMaskUtils
{
    private SupplierMaskUtils()
    {
    }

    /**
     * 手机号掩码：保留前 3 位与后 4 位，如 138****8000
     */
    public static String maskMobile(String mobile)
    {
        if (StringUtils.isBlank(mobile))
        {
            return mobile;
        }
        String value = mobile.trim();
        if (value.length() >= 8)
        {
            return value.substring(0, 3) + "****" + value.substring(value.length() - 4);
        }
        if (value.length() > 2)
        {
            return value.substring(0, 1) + "****" + value.substring(value.length() - 1);
        }
        return "****";
    }

    /**
     * 邮箱掩码：本地部分保留前 2 位（不足则 1 位），域名保持不变，如 bu***@example.com
     */
    public static String maskEmail(String email)
    {
        if (StringUtils.isBlank(email))
        {
            return email;
        }
        String value = email.trim();
        if (value.contains("***"))
        {
            return value;
        }
        int at = value.indexOf('@');
        if (at <= 0)
        {
            return value.length() > 1 ? value.charAt(0) + "***" : "***";
        }
        String local = value.substring(0, at);
        String maskedLocal = local.length() > 2 ? local.substring(0, 2) + "***" : local.charAt(0) + "***";
        return maskedLocal + value.substring(at);
    }

    /**
     * 就地脱敏实体（列表与详情共用）
     */
    public static void maskSensitive(SupplierContact contact)
    {
        contact.setMobile(maskMobile(contact.getMobile()));
        contact.setEmail(maskEmail(contact.getEmail()));
    }
}
