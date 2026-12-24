package com.bory.customer.support;

import com.bory.common.utils.StringUtils;
import com.bory.customer.domain.CustomerAddress;
import com.bory.customer.domain.CustomerContact;

/**
 * 客户敏感信息掩码工具
 * <p>
 * 手机号、邮箱、收货电话可在详情接口按 unmask 参数放明文（客户经理需要外呼）；
 * 银行账号永远只出末四位——密文只能服务端内部解密，HTTP 无解密入口。
 * 掩码值可重复调用（保持幂等），避免二次脱敏变形。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public final class CustomerMaskUtils
{
    private CustomerMaskUtils()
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
     * 联系人脱敏（列表与详情共用）
     */
    public static void maskContact(CustomerContact contact)
    {
        if (contact == null)
        {
            return;
        }
        contact.setMobile(maskMobile(contact.getMobile()));
        contact.setEmail(maskEmail(contact.getEmail()));
    }

    /**
     * 地址脱敏（列表与详情共用）
     */
    public static void maskAddress(CustomerAddress address)
    {
        if (address == null)
        {
            return;
        }
        address.setReceiverMobile(maskMobile(address.getReceiverMobile()));
    }

    /**
     * 银行账号展示串：固定 12 星 + 末四位，如 **** **** **** 8888
     */
    public static String maskBankAccount(String last4)
    {
        if (StringUtils.isBlank(last4))
        {
            return "**** **** ****";
        }
        return "**** **** **** " + last4;
    }
}
