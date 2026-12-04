package com.bory.customer.support;

import com.bory.common.utils.StringUtils;

/**
 * 客户敏感信息掩码工具
 * <p>
 * 手机号可在详情接口按 unmask 参数放明文（客户经理需要外呼）；
 * 银行账号永远只出末四位——密文只能服务端内部解密，HTTP 无解密入口。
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
