package com.bory.framework.aspectj;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alibaba.fastjson2.JSON;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * K-04 第①层：操作日志请求体的全局敏感字段排除清单。
 *
 * 判据走生产路径本身（{@link LogAspect#excludePropertyPreFilter} + fastjson2），传空注解排除即等价于
 * 一个未声明 excludeParamNames 的 @Log 端点，因此本用例覆盖"新增接口漏写声明"的场景。
 */
class LogAspectSensitiveParamExclusionTest
{
    private static final List<String> SENSITIVE_FIELDS = Arrays.asList(
            "bankAccountNo", "bankAccountHash", "creditCode", "taxNo", "taxpayerNo", "registrationNo",
            "idNo", "mobile", "phone", "phoneNumber", "email", "contactPhone", "contactEmail");

    private static final List<String> PASSWORD_FIELDS = Arrays.asList(
            "password", "oldPassword", "newPassword", "confirmPassword");

    /** 这些名字必须留在日志里，否则排障时看不出改的是哪条记录。 */
    private static final List<String> BUSINESS_FIELDS = Arrays.asList(
            "supplierName", "bankAccountLast4", "remark");

    @Test
    void sensitiveFieldsNeverReachOperParamEvenWithoutAnnotation()
    {
        String operParam = serializeWithNoAnnotationExclusion();

        for (String field : SENSITIVE_FIELDS)
        {
            assertFalse(operParam.contains(sentinel(field)),
                    "全局排除清单缺 " + field + "，未声明 excludeParamNames 的 @Log 端点会把它写进 oper_param: " + operParam);
        }
    }

    @Test
    void passwordFieldsStayExcluded()
    {
        String operParam = serializeWithNoAnnotationExclusion();

        for (String field : PASSWORD_FIELDS)
        {
            assertFalse(operParam.contains(sentinel(field)), "既有 password 类排除被改动: " + operParam);
        }
    }

    @Test
    void businessFieldsSurviveExclusion()
    {
        String operParam = serializeWithNoAnnotationExclusion();

        for (String field : BUSINESS_FIELDS)
        {
            assertTrue(operParam.contains(sentinel(field)), "排除范围过宽，业务字段一并丢失: " + operParam);
        }
    }

    private static String serializeWithNoAnnotationExclusion()
    {
        SensitivePayload payload = new SensitivePayload();
        for (String field : SENSITIVE_FIELDS)
        {
            payload.set(field, sentinel(field));
        }
        for (String field : PASSWORD_FIELDS)
        {
            payload.set(field, sentinel(field));
        }
        for (String field : BUSINESS_FIELDS)
        {
            payload.set(field, sentinel(field));
        }

        return JSON.toJSONString(payload, new LogAspect().excludePropertyPreFilter(new String[0]));
    }

    private static String sentinel(String field)
    {
        return "SENTINEL_" + field;
    }

    /** 单个载荷覆盖全部敏感命名，等价于任意携带该字段的 @RequestBody DTO。 */
    static class SensitivePayload
    {
        private final java.util.Map<String, String> values = new java.util.LinkedHashMap<>();

        void set(String field, String value)
        {
            values.put(field, value);
        }

        public String getBankAccountNo() { return value("bankAccountNo"); }
        public String getBankAccountHash() { return value("bankAccountHash"); }
        public String getCreditCode() { return value("creditCode"); }
        public String getTaxNo() { return value("taxNo"); }
        public String getTaxpayerNo() { return value("taxpayerNo"); }
        public String getRegistrationNo() { return value("registrationNo"); }
        public String getIdNo() { return value("idNo"); }
        public String getMobile() { return value("mobile"); }
        public String getPhone() { return value("phone"); }
        public String getPhoneNumber() { return value("phoneNumber"); }
        public String getEmail() { return value("email"); }
        public String getContactPhone() { return value("contactPhone"); }
        public String getContactEmail() { return value("contactEmail"); }
        public String getPassword() { return value("password"); }
        public String getOldPassword() { return value("oldPassword"); }
        public String getNewPassword() { return value("newPassword"); }
        public String getConfirmPassword() { return value("confirmPassword"); }
        public String getSupplierName() { return value("supplierName"); }
        public String getBankAccountLast4() { return value("bankAccountLast4"); }
        public String getRemark() { return value("remark"); }

        private String value(String field)
        {
            return values.get(field);
        }
    }
}
