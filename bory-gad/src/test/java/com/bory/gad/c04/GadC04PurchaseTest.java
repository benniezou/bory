package com.bory.gad.c04;

import com.bory.common.utils.SecurityUtils;
import com.bory.gad.common.support.OperatorContext;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.dao.DuplicateKeyException;
import tools.jackson.core.JacksonException;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import static com.bory.gad.c04.GadC04TestSupport.assertWarn;
import static com.bory.gad.c04.GadC04TestSupport.capture;
import static com.bory.gad.c04.GadC04TestSupport.defaultValue;
import static com.bory.gad.c04.GadC04TestSupport.initTableInfo;
import static com.bory.gad.c04.GadC04TestSupport.installDefaultMock;
import static com.bory.gad.c04.GadC04TestSupport.installMock;
import static com.bory.gad.c04.GadC04TestSupport.invoke;
import static com.bory.gad.c04.GadC04TestSupport.mockWith;
import static com.bory.gad.c04.GadC04TestSupport.newDomain;
import static com.bory.gad.c04.GadC04TestSupport.newWithMockDeps;
import static com.bory.gad.c04.GadC04TestSupport.setProperty;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mockStatic;

class GadC04PurchaseTest {

    static class TestJacksonException extends JacksonException {
        TestJacksonException(String message) {
            super(message);
        }
    }

    @BeforeAll
    static void initMybatisLambdaCache() throws Exception {
        initTableInfo(Class.forName("com.bory.gad.purchase.domain.StockReversal"));
        initTableInfo(Class.forName("com.bory.gad.purchase.domain.StockTransaction"));
    }

    @Test
    void exceptionCurrentUserIdFailureReturnsNullAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.purchase.service.impl.ExceptionServiceImpl");
        try (MockedStatic<OperatorContext> op = mockStatic(OperatorContext.class);
             GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            op.when(OperatorContext::current).thenThrow(new IllegalStateException("op-boom"));
            assertNull(invoke(serviceType, "currentUserId"));
            assertWarn(logs, "ExceptionServiceImpl 获取当前登录用户ID失败，按未登录处理",
                    IllegalStateException.class);
        }
    }

    @Test
    void exceptionPermissionCheckFailureReturnsFalseAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.purchase.service.impl.ExceptionServiceImpl");
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            security.when(() -> SecurityUtils.hasPermi("exception:view"))
                    .thenThrow(new IllegalStateException("perm-boom"));
            assertEquals(Boolean.FALSE, invoke(serviceType, "can", "exception:view"));
            assertWarn(logs, "权限校验异常，按无权限处理", IllegalStateException.class,
                    "permission=exception:view");
        }
    }

    @Test
    void financeSyncParseMissingFallsBackToCommaAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.purchase.service.impl.FinanceSyncServiceImpl");
        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            Object result = invoke(serviceType, "parseMissing", "a,b");
            assertEquals(List.of("a", "b"), result);
            assertWarn(logs, "财务同步缺失字段非合法 JSON，按逗号串兜底解析", JacksonException.class,
                    "rawLength=3");
        }
    }

    @Test
    void invoiceReadJsonStringsFallsBackToCommaAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.purchase.service.impl.InvoiceServiceImpl");
        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            Object result = invoke(serviceType, "readJsonStrings", "a,b");
            assertEquals(List.of("a", "b"), result);
            assertWarn(logs, "发票附件引用非合法 JSON，按逗号串兜底解析", JacksonException.class,
                    "jsonLength=3");
        }
    }

    @Test
    void invoicePermissionCheckFailureReturnsFalseAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.purchase.service.impl.InvoiceServiceImpl");
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            security.when(() -> SecurityUtils.hasPermi("invoice:view"))
                    .thenThrow(new IllegalStateException("perm-boom"));
            assertEquals(Boolean.FALSE, invoke(serviceType, "can", "invoice:view"));
            assertWarn(logs, "发票权限校验异常，按无权限处理", IllegalStateException.class,
                    "permission=invoice:view");
        }
    }

    @Test
    void itemQueryActionContextPermissionCheckFailureReturnsFalseAndLogsCause() throws Exception {
        Class<?> outerType = Class.forName("com.bory.gad.purchase.service.impl.ItemQueryServiceImpl");
        Class<?> actionType = Class.forName(
                "com.bory.gad.purchase.service.impl.ItemQueryServiceImpl$ActionContext");
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(outerType)) {
            security.when(() -> SecurityUtils.hasPermi("item:view"))
                    .thenThrow(new IllegalStateException("perm-boom"));
            assertEquals(Boolean.FALSE, invoke(actionType, "can", "item:view"));
            assertWarn(logs, "商品权限校验异常，按无权限处理", IllegalStateException.class,
                    "permission=item:view");
        }
    }

    @Test
    void itemQueryActionContextCurrentUserIdFailureReturnsNullAndLogsCause() throws Exception {
        Class<?> outerType = Class.forName("com.bory.gad.purchase.service.impl.ItemQueryServiceImpl");
        Class<?> actionType = Class.forName(
                "com.bory.gad.purchase.service.impl.ItemQueryServiceImpl$ActionContext");
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(outerType)) {
            security.when(SecurityUtils::getUserId).thenThrow(new IllegalStateException("uid-boom"));
            assertNull(invoke(actionType, "currentUserId"));
            assertWarn(logs, "ItemQueryServiceImpl 获取当前登录用户ID失败，按未登录处理",
                    IllegalStateException.class);
        }
    }

    @Test
    void ledgerPermissionCheckFailureReturnsFalseAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.purchase.service.impl.LedgerQueryServiceImpl");
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            security.when(() -> SecurityUtils.hasPermi("ledger:view"))
                    .thenThrow(new IllegalStateException("perm-boom"));
            assertEquals(Boolean.FALSE, invoke(serviceType, "can", "ledger:view"));
            assertWarn(logs, "台账权限校验异常，按无权限处理", IllegalStateException.class,
                    "permission=ledger:view");
        }
    }

    @Test
    void monthClosePermissionCheckFailureReturnsFalseAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.purchase.service.impl.MonthCloseServiceImpl");
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            security.when(() -> SecurityUtils.hasPermi("month:close"))
                    .thenThrow(new IllegalStateException("perm-boom"));
            assertEquals(Boolean.FALSE, invoke(serviceType, "can", "month:close"));
            assertWarn(logs, "月结权限校验异常，按无权限处理", IllegalStateException.class,
                    "permission=month:close");
        }
    }

    @Test
    void purchaseExecutionReadJsonFailureReturnsEmptyAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.purchase.service.impl.PurchaseExecutionQueryServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        installMock(svc, "objectMapper", inv ->
                "readValue".equals(inv.getMethod().getName())
                        ? throwRuntime(new TestJacksonException("bad-json"))
                        : defaultValue(inv));
        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            Object result = invoke(svc, "readJson", "not-json");
            assertEquals(Collections.emptyList(), result);
            assertWarn(logs, "采购执行单附件引用非合法 JSON，返回空列表", JacksonException.class,
                    "jsonLength=8");
        }
    }

    @Test
    void purchaseTaskReadJsonFailureReturnsEmptyAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.purchase.service.impl.PurchaseTaskQueryServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        installMock(svc, "objectMapper", inv ->
                "readValue".equals(inv.getMethod().getName())
                        ? throwRuntime(new TestJacksonException("bad-json"))
                        : defaultValue(inv));
        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            Object result = invoke(svc, "readJson", "not-json");
            assertEquals(Collections.emptyList(), result);
            assertWarn(logs, "采购任务附件引用非合法 JSON，返回空列表", JacksonException.class,
                    "jsonLength=8");
        }
    }

    @Test
    void reconciliationPermissionCheckFailureReturnsFalseAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.purchase.service.impl.ReconciliationServiceImpl");
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            security.when(() -> SecurityUtils.hasPermi("recon:view"))
                    .thenThrow(new IllegalStateException("perm-boom"));
            assertEquals(Boolean.FALSE, invoke(serviceType, "can", "recon:view"));
            assertWarn(logs, "对账差异权限校验异常，按无权限处理", IllegalStateException.class,
                    "permission=recon:view");
        }
    }

    @Test
    void requisitionCurrentDeptIdFailureReturnsNullAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.purchase.service.impl.RequisitionCommandServiceImpl");
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            security.when(SecurityUtils::getDeptId).thenThrow(new IllegalStateException("dept-boom"));
            assertNull(invoke(serviceType, "currentDeptId"));
            assertWarn(logs, "RequisitionCommandServiceImpl 获取当前部门ID失败，按无部门处理",
                    IllegalStateException.class);
        }
    }

    @Test
    void stockCountViewBookPermissionFailureReturnsFalseAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.purchase.service.impl.StockCountServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            security.when(() -> SecurityUtils.hasPermi("gad:supply:stock:count:view_book"))
                    .thenThrow(new IllegalStateException("perm-boom"));
            assertEquals(Boolean.FALSE, invoke(svc, "canViewBook"));
            assertWarn(logs, "库存盘点查看账面权限校验异常，按无权限处理", IllegalStateException.class,
                    "permission=gad:supply:stock:count:view_book");
        }
    }

    @Test
    void stockReversalConcurrentBalanceInsertConflictLogsAndContinues() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.purchase.service.impl.StockReversalTxService");
        Object svc = newWithMockDeps(serviceType);

        Object original = newDomain("com.bory.gad.purchase.domain.StockTransaction");
        setProperty(original, "id", 1L);
        setProperty(original, "direction", "OUT");
        setProperty(original, "itemId", 10L);
        setProperty(original, "locationId", 20L);
        setProperty(original, "lotNo", "L1");
        setProperty(original, "unitCode", "PCS");
        setProperty(original, "unitCost", BigDecimal.ONE);

        Object current = newDomain("com.bory.gad.purchase.domain.StockReversal");
        setProperty(current, "id", 100L);
        setProperty(current, "companyId", 3L);
        setProperty(current, "originalTransactionId", 1L);
        setProperty(current, "reversalQty", BigDecimal.ONE);

        installMock(svc, "transactionMapper", inv -> {
            String name = inv.getMethod().getName();
            if ("selectOne".equals(name)) {
                return original;
            }
            if ("insert".equals(name)) {
                return 1;
            }
            return defaultValue(inv);
        });
        installMock(svc, "balanceMapper", inv -> {
            String name = inv.getMethod().getName();
            if ("selectByDimension".equals(name)) {
                return null;
            }
            if ("insert".equals(name)) {
                return throwRuntime(new DuplicateKeyException("dup-balance"));
            }
            if ("increaseOnHandAndAvailable".equals(name)) {
                return 1;
            }
            return defaultValue(inv);
        });
        installMock(svc, "reversalMapper", inv ->
                "update".equals(inv.getMethod().getName()) ? 1 : defaultValue(inv));
        installMock(svc, "numberGenerator", inv ->
                "next".equals(inv.getMethod().getName()) ? "TXN-1" : defaultValue(inv));
        installDefaultMock(svc, "transferMapper");
        installDefaultMock(svc, "scrapMapper");
        installDefaultMock(svc, "auditTrail");
        installDefaultMock(svc, "idempotencyGuard");

        Object operator = mockWith(OperatorContext.class, inv ->
                "getOperatorId".equals(inv.getMethod().getName()) ? 1L : defaultValue(inv));

        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            invoke(svc, "post", 3L, current, operator, "key", "fp");
            assertWarn(logs, "库存余额行并发创建冲突，转条件累加", DuplicateKeyException.class,
                    "companyId=3", "itemId=10", "locationId=20", "lotNo=L1");
        }
    }

    private static RuntimeException throwRuntime(Throwable throwable) {
        if (throwable instanceof RuntimeException) {
            throw (RuntimeException) throwable;
        }
        throw new RuntimeException(throwable);
    }
}
