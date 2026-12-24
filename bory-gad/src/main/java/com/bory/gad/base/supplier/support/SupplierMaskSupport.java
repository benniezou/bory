package com.bory.gad.base.supplier.support;

/** GAD 供应商联系人敏感信息掩码（与 ERP 口径一致，独立实现，不引用 ERP 类）。 */
public final class SupplierMaskSupport {

    private SupplierMaskSupport() {
    }

    /** 手机号掩码：保留前 3 位与后 4 位，如 138****8000。 */
    public static String maskMobile(String mobile) {
        if (mobile == null || mobile.trim().isEmpty()) {
            return mobile;
        }
        String value = mobile.trim();
        if (value.length() >= 8) {
            return value.substring(0, 3) + "****" + value.substring(value.length() - 4);
        }
        if (value.length() > 2) {
            return value.substring(0, 1) + "****" + value.substring(value.length() - 1);
        }
        return "****";
    }

    /** 邮箱掩码：本地部分保留前 2 位（不足则 1 位），域名保持不变。 */
    public static String maskEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return email;
        }
        String value = email.trim();
        if (value.contains("***")) {
            return value;
        }
        int at = value.indexOf('@');
        if (at <= 0) {
            return value.length() > 1 ? value.charAt(0) + "***" : "***";
        }
        String local = value.substring(0, at);
        String maskedLocal = local.length() > 2 ? local.substring(0, 2) + "***" : local.charAt(0) + "***";
        return maskedLocal + value.substring(at);
    }
}
