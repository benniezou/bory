package com.bory.framework.aspectj;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.bory.common.annotation.Log;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.system.domain.OperLog;

/**
 * N-33 响应侧：操作日志 `sys_oper_log.json_result` 必须走同一份敏感字段排除。
 *
 * <p>请求侧自 K-04 起有全局黑名单（{@link LogAspect#EXCLUDE_PROPERTIES}）+ 端点级
 * {@code excludeParamNames} 两层排除；响应侧此前是裸 {@code JSON.toJSONString(jsonResult)}，
 * 等于「写端点入参里被排除的字段，从返回值里又整份落进日志」。{@code @Log} 的
 * {@code isSaveResponseData} 默认 true，全仓 1992 个 {@code @Log} 方法都在这个口径下，
 * 端点无需任何声明就会命中，所以这条洞不能靠逐个接口补注解收。</p>
 *
 * <p>用例直接驱动生产方法 {@link LogAspect#getControllerMethodDescription}，用测试方法上的真
 * {@code @Log} 注解做载体（{@code isSaveRequestData=false} 后 joinPoint 不再被读取，传 null 即可），
 * 因此这里断言的就是实际写库的字符串，不是重新实现的一份序列化。</p>
 */
class LogAspectResponseSanitizationTest
{
    /** 端点未声明 excludeParamNames 的普通情形（响应体落库默认开启） */
    @Log(title = "客户联系人", businessType = BusinessType.UPDATE, isSaveRequestData = false)
    private void plainWriteEndpoint()
    {
    }

    /** 端点自带排除声明的情形 */
    @Log(title = "客户联系人", businessType = BusinessType.UPDATE, isSaveRequestData = false,
            excludeParamNames = "externalRefNo")
    private void excludingWriteEndpoint()
    {
    }

    /** 全局黑名单已覆盖的命名（修复前就该被拦，红灯只可能来自「响应侧没走过滤」） */
    private static final List<String> GLOBAL_SENSITIVE = List.of(
            "mobile", "email", "phoneNumber", "bankAccountNo", "idNo", "creditCode", "password");

    /** 响应体里同样属明文、但此前只在请求侧命名的字段——响应侧统一走过滤后一并生效 */
    private static final List<String> RESPONSE_SIDE_SENSITIVE = List.of(
            "contactMobile", "visitorMobile", "receiverMobile", "telephone", "mainEmail",
            "taxpayerId", "accessToken", "appSecret", "token", "leaseToken");

    /** 排障要看得到名字，掩码列更不是明文——这些必须原样留在 json_result 里 */
    private static final List<String> MUST_SURVIVE = List.of(
            "id", "status", "supplierName", "remark", "mobileMasked", "bankAccountLast4", "idNoMasked");

    @Test
    void globalBlacklistAppliesToResponseBodyAsWell() throws Exception
    {
        String jsonResult = jsonResultOf("plainWriteEndpoint", payload());

        for (String field : GLOBAL_SENSITIVE)
        {
            assertFalse(jsonResult.contains(value(field)),
                    "响应侧未走 excludePropertyPreFilter，" + field + " 明文直接写进 json_result: " + jsonResult);
        }
    }

    /**
     * 真实响应几乎都被包在 {@code AjaxResult}(HashMap) 或行集里，而 fastjson2 的属性排除是否
     * 递归覆盖 Map 键，是本用例要证的点——不成立的话上一层断言只是假绿。
     */
    @Test
    void sensitiveKeysInsideResultWrapperAndRowListAreFiltered() throws Exception
    {
        Map<String, Object> page = new LinkedHashMap<>();
        page.put("total", 2);
        page.put("rows", List.of(payload(), payload()));
        page.put("bankAccountNo", sentinel("bankAccountNo"));

        String jsonResult = jsonResultOf("plainWriteEndpoint", AjaxResult.success(page));

        assertFalse(jsonResult.contains(value("bankAccountNo")),
                "AjaxResult/行集里的敏感键没被过滤，排除只对顶层 bean 生效: " + jsonResult);
        assertFalse(jsonResult.contains(value("contactMobile")),
                "嵌套行里的明文联系方式漏进日志: " + jsonResult);
        assertTrue(jsonResult.contains(value("supplierName")),
                "过滤过宽，行集里的业务字段一并丢失: " + jsonResult);
    }

    @Test
    void responseSidePlaintextNamesAreExcludedToo() throws Exception
    {
        String jsonResult = jsonResultOf("plainWriteEndpoint", payload());

        for (String field : RESPONSE_SIDE_SENSITIVE)
        {
            assertFalse(jsonResult.contains(value(field)),
                    "全局排除清单缺 " + field + "，响应/请求任一侧带该字段即入日志: " + jsonResult);
        }
    }

    @Test
    void maskedAndBusinessFieldsSurviveResponseExclusion() throws Exception
    {
        String jsonResult = jsonResultOf("plainWriteEndpoint", payload());

        for (String field : MUST_SURVIVE)
        {
            assertTrue(jsonResult.contains(value(field)),
                    "排除范围过宽，json_result 丢了排障必需字段 " + field + ": " + jsonResult);
        }
    }

    @Test
    void endpointExclusionAppliesToResponseBody() throws Exception
    {
        assertTrue(jsonResultOf("plainWriteEndpoint", payload()).contains(value("externalRefNo")),
                "前置条件破了：未声明排除时该字段本应留下");

        String jsonResult = jsonResultOf("excludingWriteEndpoint", payload());

        assertFalse(jsonResult.contains(value("externalRefNo")),
                "excludeParamNames 只作用于请求侧，端点级排除对响应体无效: " + jsonResult);
        assertTrue(jsonResult.contains(value("supplierName")),
                "端点级排除连带删掉了无关业务字段: " + jsonResult);
    }

    // ---------- 夹具 ----------

    /** 走生产方法拿真正入库的 json_result 字符串 */
    private static String jsonResultOf(String methodName, Object jsonResult) throws Exception
    {
        Log log = LogAspectResponseSanitizationTest.class
                .getDeclaredMethod(methodName)
                .getAnnotation(Log.class);
        assertTrue(log.isSaveResponseData(), "用例注解应保留 @Log 默认的响应落库行为");

        OperLog operLog = new OperLog();
        new LogAspect().getControllerMethodDescription(null, log, operLog, jsonResult);
        return operLog.getJsonResult();
    }

    private static ContactPayload payload()
    {
        ContactPayload payload = new ContactPayload();
        for (String field : GLOBAL_SENSITIVE)
        {
            payload.set(field, sentinel(field));
        }
        for (String field : RESPONSE_SIDE_SENSITIVE)
        {
            payload.set(field, sentinel(field));
        }
        for (String field : MUST_SURVIVE)
        {
            payload.set(field, sentinel(field));
        }
        payload.set("externalRefNo", sentinel("externalRefNo"));
        return payload;
    }

    private static String sentinel(String field)
    {
        return "SENTINEL_" + field;
    }

    /**
     * 断言域必须带 JSON 值定界：裸串会把 SENTINEL_mobile 命中到 SENTINEL_mobileMasked 上，
     * 把 SENTINEL_phone 命中到 SENTINEL_phoneNumber 上——排除生效与失效都读得出结果。
     */
    private static String value(String field)
    {
        return "\"" + sentinel(field) + "\"";
    }

    /** 单个载荷覆盖全部响应命名，等价于任意携带该字段的返回实体/VO */
    static class ContactPayload
    {
        private final Map<String, String> values = new LinkedHashMap<>();

        void set(String field, String value)
        {
            values.put(field, value);
        }

        public String getId() { return value("id"); }
        public String getStatus() { return value("status"); }
        public String getMobile() { return value("mobile"); }
        public String getEmail() { return value("email"); }
        public String getPhoneNumber() { return value("phoneNumber"); }
        public String getBankAccountNo() { return value("bankAccountNo"); }
        public String getIdNo() { return value("idNo"); }
        public String getCreditCode() { return value("creditCode"); }
        public String getPassword() { return value("password"); }
        public String getContactMobile() { return value("contactMobile"); }
        public String getVisitorMobile() { return value("visitorMobile"); }
        public String getReceiverMobile() { return value("receiverMobile"); }
        public String getTelephone() { return value("telephone"); }
        public String getMainEmail() { return value("mainEmail"); }
        public String getTaxpayerId() { return value("taxpayerId"); }
        public String getAccessToken() { return value("accessToken"); }
        public String getAppSecret() { return value("appSecret"); }
        public String getToken() { return value("token"); }
        public String getLeaseToken() { return value("leaseToken"); }
        public String getMobileMasked() { return value("mobileMasked"); }
        public String getBankAccountLast4() { return value("bankAccountLast4"); }
        public String getIdNoMasked() { return value("idNoMasked"); }
        public String getSupplierName() { return value("supplierName"); }
        public String getRemark() { return value("remark"); }
        public String getExternalRefNo() { return value("externalRefNo"); }

        private String value(String field)
        {
            return values.get(field);
        }
    }
}
