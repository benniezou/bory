package com.bory.gad.c04;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.gad.common.support.OperatorContext;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import tools.jackson.core.JacksonException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static com.bory.gad.c04.GadC04TestSupport.assertWarn;
import static com.bory.gad.c04.GadC04TestSupport.capture;
import static com.bory.gad.c04.GadC04TestSupport.defaultValue;
import static com.bory.gad.c04.GadC04TestSupport.getProperty;
import static com.bory.gad.c04.GadC04TestSupport.initTableInfo;
import static com.bory.gad.c04.GadC04TestSupport.installDefaultMock;
import static com.bory.gad.c04.GadC04TestSupport.installMock;
import static com.bory.gad.c04.GadC04TestSupport.invoke;
import static com.bory.gad.c04.GadC04TestSupport.mockWith;
import static com.bory.gad.c04.GadC04TestSupport.newDomain;
import static com.bory.gad.c04.GadC04TestSupport.newWithMockDeps;
import static com.bory.gad.c04.GadC04TestSupport.setProperty;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

class GadC04SiteResourceVehicleVendorTest {

    static class TestJacksonException extends JacksonException {
        TestJacksonException(String message) {
            super(message);
        }
    }

    @BeforeAll
    static void initMybatisLambdaCache() throws Exception {
        initTableInfo(Class.forName("com.bory.gad.resource.exchange.domain.ResourceImportBatch"));
        initTableInfo(Class.forName("com.bory.gad.resource.exchange.domain.ResourceImportLine"));
    }

    @Test
    void expenseAllocationRuleConfigInvalidJsonReturnsFalseAndLogsCause() throws Exception {
        Class<?> supportType = Class.forName(
                "com.bory.gad.expense.allocation.service.impl.ExpenseAllocationSupport");
        try (GadC04TestSupport.LogCapture logs = capture(supportType)) {
            Object result = invoke(supportType, "ruleConfigSupportsRatios", "{bad");
            assertEquals(Boolean.FALSE, result);
            assertWarn(logs, "分摊规则配置非合法 JSON，按不支持 ratios 处理", JacksonException.class,
                    "ruleConfigLength=4");
        }
    }

    @Test
    void archiveSupportInvalidModesJsonReturnsNullAndLogsCause() throws Exception {
        Class<?> supportType = Class.forName(
                "com.bory.gad.resource.archive.service.impl.ArchiveSupport");
        try (GadC04TestSupport.LogCapture logs = capture(supportType)) {
            Object result = invoke(supportType, "parseModesOrNull", "{bad");
            assertNull(result);
            assertWarn(logs, "分类允许形态配置非合法 JSON，按无配置处理", JacksonException.class,
                    "jsonLength=4");
        }
    }

    @Test
    void resourceImportPrecheckInvalidLineMarksInvalidAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.resource.exchange.service.impl.ResourceImportBatchServiceImpl");
        Object svc = newWithMockDeps(serviceType);

        Object batch = newDomain("com.bory.gad.resource.exchange.domain.ResourceImportBatch");
        setProperty(batch, "id", 21L);
        setProperty(batch, "companyId", 11L);
        setProperty(batch, "status", "UPLOADED");
        Object line = newDomain("com.bory.gad.resource.exchange.domain.ResourceImportLine");
        setProperty(line, "id", 31L);
        setProperty(line, "batchId", 21L);
        setProperty(line, "rawData", "{bad");
        setProperty(line, "status", "PENDING");

        installDefaultMock(svc, "txService");
        installMock(svc, "batchMapper", inv ->
                "selectById".equals(inv.getMethod().getName()) ? batch : defaultValue(inv));
        installMock(svc, "lineMapper", inv ->
                "selectList".equals(inv.getMethod().getName())
                        ? new ArrayList<>(List.of(line)) : defaultValue(inv));
        installMock(svc, "idempotencyGuard", inv -> {
            String name = inv.getMethod().getName();
            if ("requireKey".equals(name)) {
                return "key";
            }
            if ("findReplayResult".equals(name)) {
                return null;
            }
            return defaultValue(inv);
        });
        installDefaultMock(svc, "companyScopeResolver");

        OperatorContext operator = (OperatorContext) mockWith(OperatorContext.class, inv ->
                "getOperatorId".equals(inv.getMethod().getName()) ? 1L : defaultValue(inv));
        try (MockedStatic<OperatorContext> op = mockStatic(OperatorContext.class);
             GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            op.when(OperatorContext::current).thenReturn(operator);
            invoke(svc, "precheck", 11L, 21L, "raw-key");
            assertEquals("INVALID", getProperty(line, "status"));
            assertWarn(logs, "资源导入预检明细校验失败", ServiceException.class,
                    "companyId=11", "batchId=21", "lineId=31");
        }
    }

    @Test
    void officeSiteResolveLocationNameFailureReturnsNullAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.site.office.service.impl.OfficeSiteServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        Class<?> gatewayType = Class.forName(
                "com.bory.gad.site.office.gateway.OfficeSiteLocationGateway");
        Object gateway = mockWith(gatewayType, inv ->
                "validateForBusiness".equals(inv.getMethod().getName())
                        ? throwRuntime(new IllegalStateException("loc-boom"))
                        : defaultValue(inv));
        installMock(svc, "locationGatewayProvider", inv ->
                "getIfAvailable".equals(inv.getMethod().getName()) ? gateway : defaultValue(inv));
        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            assertNull(invoke(svc, "resolveLocationName", 1L, 2L));
            assertWarn(logs, "解析办公场所地点名称失败，地点名称留空", IllegalStateException.class,
                    "companyId=1", "locationId=2");
        }
    }

    @Test
    void officeSiteStatusFromSnapshotInvalidJsonReturnsNullAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.site.office.service.impl.OfficeSiteServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        installMock(svc, "objectMapper", inv ->
                "readTree".equals(inv.getMethod().getName())
                        ? throwRuntime(new IllegalStateException("snap-boom"))
                        : defaultValue(inv));
        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            assertNull(invoke(svc, "statusFromSnapshot", "{bad"));
            assertWarn(logs, "办公场所历史快照状态解析失败，状态留空", IllegalStateException.class,
                    "snapshotLength=4");
        }
    }

    @Test
    void officeSiteCurrentUserIdFailureReturnsNullAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.site.office.service.impl.OfficeSiteServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            security.when(SecurityUtils::getUserId).thenThrow(new IllegalStateException("uid-boom"));
            assertNull(invoke(svc, "currentUserId"));
            assertWarn(logs, "OfficeSiteServiceImpl 获取当前登录用户ID失败，按未登录处理",
                    IllegalStateException.class);
        }
    }

    @Test
    void siteImportRowFailureCollectsFailureAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.site.service.impl.SiteServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        installMock(svc, "siteMapper", inv ->
                "selectList".equals(inv.getMethod().getName()) ? new ArrayList<>() : defaultValue(inv));
        installMock(svc, "transactionManager", inv ->
                "getTransaction".equals(inv.getMethod().getName())
                        ? throwRuntime(new IllegalStateException("tx-boom"))
                        : defaultValue(inv));
        Object row = newDomain("com.bory.gad.site.domain.vo.SiteExcelVO");
        setProperty(row, "siteCode", "S001");
        setProperty(row, "siteName", "地点A");
        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            String message = String.valueOf(invoke(svc, "importSite", List.of(row), false));
            assertTrue(message.contains("失败 1 条"));
            assertTrue(message.contains("S001"));
            assertWarn(logs, "地点导入第 2 行处理失败", IllegalStateException.class,
                    "code=S001");
        }
    }

    @Test
    void siteToJsonSerializationFailureFallsBackToStringAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.site.service.impl.SiteServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        installMock(svc, "objectMapper", inv ->
                "writeValueAsString".equals(inv.getMethod().getName())
                        ? throwRuntime(new IllegalStateException("json-boom"))
                        : defaultValue(inv));
        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            assertEquals("abc", invoke(svc, "toJson", "abc"));
            assertWarn(logs, "地点变更快照序列化失败，回落字符串形式", IllegalStateException.class,
                    "type=java.lang.String");
        }
    }

    @Test
    void siteCurrentOperatorFailureFallsBackToSystemAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.site.service.impl.SiteServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            security.when(SecurityUtils::getUsername).thenThrow(new IllegalStateException("name-boom"));
            assertEquals("SYSTEM", invoke(svc, "currentOperator"));
            assertWarn(logs, "SiteServiceImpl 获取当前登录用户名失败，回落 SYSTEM",
                    IllegalStateException.class);
        }
    }

    @Test
    void vehicleApplicationReviewSnapshotFailureFallsBackToEmptyAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.vehicle.operation.service.impl.VehicleApplicationServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        installMock(svc, "objectMapper", inv ->
                "writeValueAsString".equals(inv.getMethod().getName())
                        ? throwRuntime(new IllegalStateException("json-boom"))
                        : defaultValue(inv));
        Object application = newDomain("com.bory.gad.vehicle.operation.domain.VehicleApplication");
        setProperty(application, "id", 5L);
        setProperty(application, "applicationNo", "VA001");
        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            assertEquals("{}", invoke(svc, "buildReviewSnapshot", application));
            assertWarn(logs, "用车申请审核快照序列化失败，回落空快照", IllegalStateException.class,
                    "applicationId=5", "applicationNo=VA001");
        }
    }

    @Test
    void vehicleCategoryCurrentUserIdFailureReturnsNullAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.vehicle.service.impl.VehicleCategoryServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            security.when(SecurityUtils::getUserId).thenThrow(new IllegalStateException("uid-boom"));
            assertNull(invoke(svc, "currentUserId"));
            assertWarn(logs, "VehicleCategoryServiceImpl 获取当前登录用户ID失败，按未登录处理",
                    IllegalStateException.class);
        }
    }

    @Test
    void vehicleCurrentUserIdFailureReturnsNullAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.vehicle.service.impl.VehicleServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            security.when(SecurityUtils::getUserId).thenThrow(new IllegalStateException("uid-boom"));
            assertNull(invoke(svc, "currentUserId"));
            assertWarn(logs, "VehicleServiceImpl 获取当前登录用户ID失败，按未登录处理",
                    IllegalStateException.class);
        }
    }

    @Test
    void vendorCategoryOperatorUsernameFailureFallsBackAndLogsCause() throws Exception {
        Class<?> operatorType = Class.forName("com.bory.gad.vendor.service.VendorCategoryOperator");
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(operatorType)) {
            security.when(SecurityUtils::getUserId).thenReturn(7L);
            security.when(SecurityUtils::getUsername)
                    .thenThrow(new IllegalStateException("name-boom"));
            Object operator = invoke(operatorType, "current");
            assertEquals(7L, getProperty(operator, "operatorId"));
            assertEquals("user-7", getProperty(operator, "operatorName"));
            assertWarn(logs, "获取当前登录用户名失败，操作人快照使用 user-7 兜底",
                    IllegalStateException.class, "operatorId=7");
        }
    }

    @Test
    void vendorCategoryQueryCurrentUserIdFailureReturnsNullAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.vendor.service.impl.VendorCategoryQueryServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            security.when(SecurityUtils::getUserId).thenThrow(new IllegalStateException("uid-boom"));
            assertNull(invoke(svc, "currentUserId"));
            assertWarn(logs, "VendorCategoryQueryServiceImpl 获取当前登录用户ID失败，按未登录处理",
                    IllegalStateException.class);
        }
    }

    @Test
    void vendorQueryBlockerCheckerFailureDegradesToBlockedAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.vendor.service.impl.VendorQueryServiceImpl");
        Object svc = newVendorQueryService(serviceType);
        Object entity = vendorEntity();
        installMock(svc, "providerMapper", inv ->
                "selectAccessibleById".equals(inv.getMethod().getName()) ? entity : defaultValue(inv));
        installMock(svc, "actionCheckService", inv -> {
            String name = inv.getMethod().getName();
            if ("hasCheckerFor".equals(name)) {
                return true;
            }
            if ("check".equals(name)) {
                return throwRuntime(new ServiceException("checker-boom"));
            }
            return defaultValue(inv);
        });

        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            Object result = invoke(svc, "getBlockersInCompany", 3L, 4L, "CLOSE");
            assertEquals(Boolean.FALSE, invoke(result, "isCanExecute"));
            assertEquals(Boolean.FALSE, invoke(result, "isCheckerAvailable"));
            @SuppressWarnings("unchecked")
            List<Object> blockers = (List<Object>) invoke(result, "getBlockers");
            assertEquals(1, blockers.size());
            assertEquals("CHECKER_UNAVAILABLE", getProperty(blockers.get(0), "code"));
            assertWarn(logs, "服务商动作阻止项检查器不可用，按阻断降级", ServiceException.class,
                    "companyId=3", "providerId=4", "action=CLOSE");
        }
    }

    @Test
    void vendorQuerySupplierLatestFailureDegradesToSnapshotAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.vendor.service.impl.VendorQueryServiceImpl");
        Object svc = newVendorQueryService(serviceType);
        Class<?> gatewayType = Class.forName("com.bory.gad.vendor.gateway.SupplierGateway");
        Object gateway = mockWith(gatewayType, inv ->
                "getSupplier".equals(inv.getMethod().getName())
                        ? throwRuntime(new RuntimeException("supplier-boom"))
                        : defaultValue(inv));
        installMock(svc, "supplierProvider", inv ->
                "getIfAvailable".equals(inv.getMethod().getName()) ? gateway : defaultValue(inv));

        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            Object result = invoke(svc, "buildSupplier", vendorEntity());
            assertEquals(Boolean.FALSE, getProperty(result, "latestDataAvailable"));
            String reason = String.valueOf(getProperty(result, "latestUnavailableReason"));
            assertTrue(reason.contains("供应商模块查询失败"));
            assertWarn(logs, "供应商最新信息查询失败，降级为建档快照", RuntimeException.class,
                    "companyId=3", "supplierId=55");
        }
    }

    @Test
    void vendorQueryPreviewableFileFailureDegradesToEmptyAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.vendor.service.impl.VendorQueryServiceImpl");
        Object svc = newVendorQueryService(serviceType);
        Class<?> gatewayType = Class.forName("com.bory.gad.vendor.gateway.VendorFileGateway");
        Object gateway = mockWith(gatewayType, inv ->
                "getPreviewableFileIds".equals(inv.getMethod().getName())
                        ? throwRuntime(new RuntimeException("file-boom"))
                        : defaultValue(inv));
        installMock(svc, "fileProvider", inv ->
                "getIfAvailable".equals(inv.getMethod().getName()) ? gateway : defaultValue(inv));

        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            Object result = invoke(svc, "resolvePreviewableFileIds", 3L, List.of(1L, 2L));
            assertEquals(Collections.emptySet(), result);
            assertWarn(logs, "附件可预览文件查询失败，预览标记降级为不可预览", RuntimeException.class,
                    "companyId=3", "fileCount=2");
        }
    }

    @Test
    void vendorQueryContractLatestFailureDegradesToSnapshotStatusAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.vendor.service.impl.VendorQueryServiceImpl");
        Object svc = newVendorQueryService(serviceType);
        Class<?> gatewayType = Class.forName("com.bory.gad.vendor.gateway.ContractStatusGateway");
        Object gateway = mockWith(gatewayType, inv ->
                "getLatestStatuses".equals(inv.getMethod().getName())
                        ? throwRuntime(new RuntimeException("contract-boom"))
                        : defaultValue(inv));
        installMock(svc, "contractProvider", inv ->
                "getIfAvailable".equals(inv.getMethod().getName()) ? gateway : defaultValue(inv));
        Object ref = newDomain("com.bory.gad.vendor.domain.VendorContractRef");
        setProperty(ref, "id", 1L);
        setProperty(ref, "contractId", 9L);
        setProperty(ref, "contractStatusSnapshot", "ACTIVE");

        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            @SuppressWarnings("unchecked")
            List<Object> result = (List<Object>) invoke(svc, "buildContracts", 3L, List.of(ref));
            assertEquals(1, result.size());
            assertEquals(Boolean.FALSE, getProperty(result.get(0), "latestStatusAvailable"));
            assertEquals("ACTIVE", getProperty(result.get(0), "contractStatus"));
            String reason = String.valueOf(getProperty(result.get(0), "latestUnavailableReason"));
            assertTrue(reason.contains("合同模块查询失败"));
            assertWarn(logs, "合同最新状态查询失败，降级为快照状态", RuntimeException.class,
                    "companyId=3", "contractCount=1");
        }
    }

    @Test
    void vendorQueryApplyCheckerFailureDisablesActionAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.vendor.service.impl.VendorQueryServiceImpl");
        Object svc = newVendorQueryService(serviceType);
        installMock(svc, "actionCheckService", inv ->
                "check".equals(inv.getMethod().getName())
                        ? throwRuntime(new ServiceException("checker-boom"))
                        : defaultValue(inv));
        Object vo = newDomain("com.bory.gad.vendor.vo.VendorAvailableActionVO");

        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            invoke(svc, "applyCheckerResult", vo, vendorEntity(), "CLOSE");
            assertEquals(Boolean.FALSE, getProperty(vo, "enabled"));
            String reason = String.valueOf(getProperty(vo, "disabledReason"));
            assertTrue(reason.contains("checker-boom"));
            assertWarn(logs, "服务商动作检查器校验失败，动作按不可用降级", ServiceException.class,
                    "providerId=4", "actionCode=CLOSE");
        }
    }

    @Test
    void vendorQueryActionPermissionGatewayFailureDegradesToEmptyAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.vendor.service.impl.VendorQueryServiceImpl");
        Object svc = newVendorQueryService(serviceType);
        Class<?> gatewayType = Class.forName(
                "com.bory.gad.vendor.gateway.VendorActionPermissionGateway");
        Object gateway = mockWith(gatewayType, inv ->
                "grantedActionPermissions".equals(inv.getMethod().getName())
                        ? throwRuntime(new RuntimeException("perm-gateway-boom"))
                        : defaultValue(inv));
        installMock(svc, "actionPermissionProvider", inv ->
                "getIfAvailable".equals(inv.getMethod().getName()) ? gateway : defaultValue(inv));

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            security.when(SecurityUtils::getUserId).thenReturn(9L);
            Object result = invoke(svc, "resolveGrantedActionPermissions");
            assertEquals(Set.of(), result);
            assertWarn(logs, "服务商动作权限网关查询失败，权限集合降级为空", RuntimeException.class,
                    "userId=9");
        }
    }

    @Test
    void vendorQueryCurrentUserIdFailureReturnsNullAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.vendor.service.impl.VendorQueryServiceImpl");
        Object svc = newVendorQueryService(serviceType);
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            security.when(SecurityUtils::getUserId).thenThrow(new IllegalStateException("uid-boom"));
            assertNull(invoke(svc, "currentUserId"));
            assertWarn(logs, "VendorQueryServiceImpl 获取当前登录用户ID失败，按未登录处理",
                    IllegalStateException.class);
        }
    }

    private static Object newVendorQueryService(Class<?> serviceType) throws Exception {
        Object svc = newWithMockDeps(serviceType);
        installDefaultMock(svc, "providerMapper");
        installDefaultMock(svc, "locationMapper");
        installDefaultMock(svc, "attachmentMapper");
        installDefaultMock(svc, "contractRefMapper");
        installDefaultMock(svc, "historyMapper");
        installDefaultMock(svc, "statusHistoryMapper");
        installDefaultMock(svc, "actionCheckService");
        installDefaultMock(svc, "dataPermissionProvider");
        installDefaultMock(svc, "supplierProvider");
        installDefaultMock(svc, "fileProvider");
        installDefaultMock(svc, "contractProvider");
        installDefaultMock(svc, "actionPermissionProvider");
        return svc;
    }

    private static Object vendorEntity() throws Exception {
        Object entity = newDomain("com.bory.gad.vendor.domain.Vendor");
        setProperty(entity, "id", 4L);
        setProperty(entity, "companyId", 3L);
        setProperty(entity, "supplierId", 55L);
        setProperty(entity, "providerNo", "V001");
        setProperty(entity, "status", "ACTIVE");
        return entity;
    }

    private static RuntimeException throwRuntime(Throwable throwable) {
        if (throwable instanceof RuntimeException) {
            throw (RuntimeException) throwable;
        }
        throw new RuntimeException(throwable);
    }
}
