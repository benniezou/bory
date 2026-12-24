package com.bory.web.controller;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import com.alibaba.fastjson2.JSON;
import com.bory.common.annotation.Log;
import com.bory.customer.domain.CustomerBank;
import com.bory.framework.aspectj.LogAspect;
import com.bory.gad.base.supplier.dto.SupplierBankAccountUpsertRequest;
import com.bory.scm.supplier.domain.SupplierBankAccount;
import com.bory.web.controller.customer.info.CustomerBankController;
import com.bory.web.controller.gad.base.GadSupplierBankAccountController;
import com.bory.web.controller.scm.supplier.bank.SupplierBankAccountController;
import org.junit.jupiter.api.Test;

/**
 * N-32：银行账户写接口的操作日志请求体不得含 bankAccountNo 明文。
 * 判据复用生产路径本身（@Log.excludeParamNames + LogAspect.excludePropertyPreFilter + fastjson2），不另造序列化器。
 */
class BankAccountNoLogMaskTest
{
    private static final String PLAIN_ACCOUNT_NO = "6222021234567890123";
    private static final String PLAIN_ID_NO = "320583199001011234";

    @Test
    void gadSupplierCreateHidesPlainAccountNo() throws Exception
    {
        SupplierBankAccountUpsertRequest request = new SupplierBankAccountUpsertRequest();
        request.setAccountName("昆山高晟");
        request.setBankName("中国银行");
        request.setBankAccountNo(PLAIN_ACCOUNT_NO);

        assertHides(GadSupplierBankAccountController.class, "create",
                new Class<?>[] { Long.class, SupplierBankAccountUpsertRequest.class, String.class }, request);
    }

    @Test
    void gadSupplierUpdateHidesPlainAccountNo() throws Exception
    {
        SupplierBankAccountUpsertRequest request = new SupplierBankAccountUpsertRequest();
        request.setAccountName("昆山高晟");
        request.setBankAccountNo(PLAIN_ACCOUNT_NO);

        assertHides(GadSupplierBankAccountController.class, "update",
                new Class<?>[] { Long.class, Long.class, SupplierBankAccountUpsertRequest.class, String.class },
                request);
    }

    @Test
    void scmSupplierAddHidesPlainAccountNo() throws Exception
    {
        SupplierBankAccount account = new SupplierBankAccount();
        account.setAccountName("昆山高晟");
        account.setBankAccountNo(PLAIN_ACCOUNT_NO);

        assertHides(SupplierBankAccountController.class, "add",
                new Class<?>[] { SupplierBankAccount.class }, account);
    }

    @Test
    void scmSupplierEditHidesPlainAccountNo() throws Exception
    {
        SupplierBankAccount account = new SupplierBankAccount();
        account.setAccountName("昆山高晟");
        account.setBankAccountNo(PLAIN_ACCOUNT_NO);

        assertHides(SupplierBankAccountController.class, "edit",
                new Class<?>[] { SupplierBankAccount.class }, account);
    }

    @Test
    void customerBankAddHidesPlainAccountNo() throws Exception
    {
        CustomerBank bank = new CustomerBank();
        bank.setAccountName("昆山高晟");
        bank.setBankAccountNo(PLAIN_ACCOUNT_NO);

        assertHides(CustomerBankController.class, "add", new Class<?>[] { CustomerBank.class }, bank);
    }

    @Test
    void customerBankEditHidesPlainAccountNo() throws Exception
    {
        CustomerBank bank = new CustomerBank();
        bank.setAccountName("昆山高晟");
        bank.setBankAccountNo(PLAIN_ACCOUNT_NO);

        assertHides(CustomerBankController.class, "edit", new Class<?>[] { CustomerBank.class }, bank);
    }

    /**
     * 探针有效性：排除机制本身必须起作用，否则上面的通过可能只是断言域为空。
     * 探针字段必须选在全局兜底清单之外的真实字段名（`bankAccountNo` 自 K-04 起已被全局排除，
     * 用它做"不排除即泄漏"会永远为假）；`idNoEncrypted` 是 EmployeeController 靠接口级声明排除的字段。
     */
    @Test
    void annotationExclusionHasTeethForNamesOutsideGlobalFloor()
    {
        PlainAccountPayload payload = new PlainAccountPayload();
        payload.accountName = "昆山高晟";
        payload.idNoEncrypted = PLAIN_ID_NO;

        String leaked = JSON.toJSONString(payload, new LogAspect().excludePropertyPreFilter(new String[0]));
        String masked = JSON.toJSONString(payload,
                new LogAspect().excludePropertyPreFilter(new String[] { "idNoEncrypted" }));

        assertTrue(leaked.contains(PLAIN_ID_NO), "探针失效：未排除时序列化结果已不含明文，断言域为空");
        assertFalse(masked.contains(PLAIN_ID_NO), "探针失效：excludeParamNames 未生效，断言无法反映缺陷");
        assertTrue(masked.contains("昆山高晟"), "探针失效：排除清单连带吞掉业务字段");
    }

    /** 全局兜底探针：接口级什么都不声明时，账号明文仍不得进 oper_param。 */
    @Test
    void globalFloorHidesAccountNoWithoutAnnotation()
    {
        PlainAccountPayload payload = new PlainAccountPayload();
        payload.accountName = "昆山高晟";
        payload.bankAccountNo = PLAIN_ACCOUNT_NO;

        String operParam = JSON.toJSONString(payload, new LogAspect().excludePropertyPreFilter(new String[0]));

        assertFalse(operParam.contains(PLAIN_ACCOUNT_NO),
                "全局排除清单不含 bankAccountNo，未声明 excludeParamNames 的端点会写明文进 oper_param: " + operParam);
        assertTrue(operParam.contains("昆山高晟"), "全局兜底范围过宽，业务字段一并丢失: " + operParam);
    }

    /** 日志层白名单契约：GAD 两个写端点的 @Log 自身必须声明排除，不依赖 DTO 注解兜底。 */
    @Test
    void gadSupplierEndpointsDeclareLogExclusion() throws Exception
    {
        assertLogExcludesAccountNo(GadSupplierBankAccountController.class, "create",
                new Class<?>[] { Long.class, SupplierBankAccountUpsertRequest.class, String.class });
        assertLogExcludesAccountNo(GadSupplierBankAccountController.class, "update",
                new Class<?>[] { Long.class, Long.class, SupplierBankAccountUpsertRequest.class, String.class });
    }

    /** 仅用于校验用例本身有约束力的测试载荷（不带任何生产注解）。 */
    static class PlainAccountPayload
    {
        public String accountName;
        public String bankAccountNo;
        public String idNoEncrypted;
    }

    private static void assertLogExcludesAccountNo(Class<?> controller, String method, Class<?>[] paramTypes)
    {
        Log log = logAnnotation(controller, method, paramTypes);

        assertTrue(Arrays.asList(log.excludeParamNames()).contains("bankAccountNo"),
                controller.getSimpleName() + "." + method + " 的 @Log 未排除 bankAccountNo");
    }

    private static void assertHides(Class<?> controller, String method, Class<?>[] paramTypes, Object requestBody)
    {
        Log log = logAnnotation(controller, method, paramTypes);
        String operParam = JSON.toJSONString(requestBody,
                new LogAspect().excludePropertyPreFilter(log.excludeParamNames()));

        assertFalse(operParam.contains(PLAIN_ACCOUNT_NO),
                controller.getSimpleName() + "." + method + " 会把明文银行账号写入 sys_oper_log.oper_param: " + operParam);
        assertTrue(operParam.contains("昆山高晟"),
                controller.getSimpleName() + "." + method + " 排除范围过宽，业务字段一并丢失: " + operParam);
    }

    private static Log logAnnotation(Class<?> controller, String method, Class<?>[] paramTypes)
    {
        Log log;
        try
        {
            log = controller.getMethod(method, paramTypes).getAnnotation(Log.class);
        }
        catch (NoSuchMethodException e)
        {
            throw new AssertionError("控制器方法签名与用例不一致: " + controller.getName() + "#" + method, e);
        }
        assertNotNull(log, controller.getSimpleName() + "." + method + " 缺 @Log，请求体序列化路径需同步复核");
        return log;
    }
}
