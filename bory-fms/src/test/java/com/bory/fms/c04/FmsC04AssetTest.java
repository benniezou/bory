package com.bory.fms.c04;

import com.bory.common.utils.SecurityUtils;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.dao.DuplicateKeyException;

import java.util.ArrayList;
import java.util.List;

import static com.bory.fms.c04.FmsC04TestSupport.assertWarn;
import static com.bory.fms.c04.FmsC04TestSupport.capture;
import static com.bory.fms.c04.FmsC04TestSupport.defaultValue;
import static com.bory.fms.c04.FmsC04TestSupport.getProperty;
import static com.bory.fms.c04.FmsC04TestSupport.installDefaultMock;
import static com.bory.fms.c04.FmsC04TestSupport.installMock;
import static com.bory.fms.c04.FmsC04TestSupport.invoke;
import static com.bory.fms.c04.FmsC04TestSupport.newDomain;
import static com.bory.fms.c04.FmsC04TestSupport.newWithMockDeps;
import static com.bory.fms.c04.FmsC04TestSupport.setProperty;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * C-04 资产域异常吞噬守卫（EAM-00-B B5：随 gad.asset 析出归 FMS，自 GadC04AffairAssetCanteenTest 拆入）。
 */
class FmsC04AssetTest {

    @Test
    void assetAuditSupportFallsBackAndLogsAllThreeSecurityFailures() throws Exception {
        Class<?> supportType = Class.forName("com.bory.fms.asset.service.impl.AssetAuditSupport");
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             FmsC04TestSupport.LogCapture logs = capture(supportType)) {
            security.when(SecurityUtils::getUsername)
                    .thenThrow(new IllegalStateException("no-username"));
            security.when(SecurityUtils::getUserId)
                    .thenThrow(new IllegalStateException("no-userid"));
            security.when(SecurityUtils::getLoginUser)
                    .thenThrow(new IllegalStateException("no-login"));

            assertEquals("system", invoke(supportType, "currentOperator"));
            assertNull(invoke(supportType, "currentUserId"));
            assertEquals("system", invoke(supportType, "currentOperatorName"));

            assertWarn(logs, "AssetAuditSupport.currentOperator 获取当前登录用户名失败", IllegalStateException.class);
            assertWarn(logs, "AssetAuditSupport.currentUserId 获取当前登录用户ID失败", IllegalStateException.class);
            assertWarn(logs, "AssetAuditSupport.currentOperatorName 获取当前展示操作人失败", IllegalStateException.class);
        }
    }

    @Test
    void assetInfoImportRowFailureCollectsFailureAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.fms.asset.service.impl.AssetInfoServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        installMock(svc, "categoryMapper", inv ->
                "selectList".equals(inv.getMethod().getName()) ? new ArrayList<>() : defaultValue(inv));
        installMock(svc, "orgReadService", inv ->
                "listAll".equals(inv.getMethod().getName()) ? new ArrayList<>() : defaultValue(inv));
        installMock(svc, "userMapper", inv ->
                "selectList".equals(inv.getMethod().getName()) ? new ArrayList<>() : defaultValue(inv));
        installMock(svc, "siteRefQueryPort", inv ->
                "findEnabled".equals(inv.getMethod().getName()) ? new ArrayList<>() : defaultValue(inv));
        installMock(svc, "transactionManager", inv ->
                "getTransaction".equals(inv.getMethod().getName())
                        ? throwRuntime(new IllegalStateException("tx-boom"))
                        : defaultValue(inv));

        Object row = newDomain("com.bory.fms.asset.domain.vo.AssetInfoExcelVO");
        setProperty(row, "assetCode", "A001");
        setProperty(row, "assetName", "资产A");

        try (FmsC04TestSupport.LogCapture logs = capture(serviceType)) {
            Object message = invoke(svc, "importAsset", List.of(row), false);
            String text = String.valueOf(message);
            assertTrue(text.contains("失败 1 条"));
            assertTrue(text.contains("A001"));
            assertWarn(logs, "资产导入第 2 行处理失败", IllegalStateException.class,
                    "assetCode=A001");
        }
    }

    @Test
    void assetItArchiveDuplicateKeyDegradesToSkipAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.fms.asset.service.impl.AssetItArchiveServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        Object asset = newDomain("com.bory.fms.asset.domain.AssetInfo");
        setProperty(asset, "id", 1L);
        setProperty(asset, "assetCode", "AST001");
        setProperty(asset, "assetName", "电脑");
        setProperty(asset, "assetCategory", "COMPUTER");
        setProperty(asset, "assetStatus", "IDLE");
        setProperty(asset, "categoryName", "台式机");
        installMock(svc, "assetInfoMapper", inv ->
                "selectById".equals(inv.getMethod().getName()) ? asset : defaultValue(inv));
        installMock(svc, "computerMapper", inv -> {
            String name = inv.getMethod().getName();
            if ("selectCount".equals(name)) {
                return 0L;
            }
            if ("insert".equals(name)) {
                return throwRuntime(new DuplicateKeyException("uk_it_computer_asset_active"));
            }
            return defaultValue(inv);
        });
        installDefaultMock(svc, "deviceCodeSupport");
        installDefaultMock(svc, "equipmentLinkMapper");

        try (FmsC04TestSupport.LogCapture logs = capture(serviceType)) {
            Object result = invoke(svc, "importAssets", "COMPUTER", List.of(1L));
            assertEquals(0, getProperty(result, "successCount"));
            assertEquals(1, getProperty(result, "skipCount"));
            assertWarn(logs, "IT档案归档并发重复引入降级跳过", DuplicateKeyException.class,
                    "assetId=1", "assetCode=AST001", "itType=COMPUTER");
        }
    }

    @Test
    void assetDepreciationWatchdogNonNumericConfigFallsBackAndLogsCause() throws Exception {
        Class<?> taskType = Class.forName("com.bory.fms.asset.task.AssetDepreciationWatchdogTask");
        Object svc = newWithMockDeps(taskType);
        installMock(svc, "configService", inv ->
                "selectConfigByKey".equals(inv.getMethod().getName()) ? "abc" : defaultValue(inv));
        try (FmsC04TestSupport.LogCapture logs = capture(taskType)) {
            Object minutes = invoke(svc, "staleMinutes");
            assertEquals(30, minutes);
            assertWarn(logs, "折旧看门狗超时阈值配置非数字", NumberFormatException.class,
                    "key=asset.depreciation.staleMinutes", "defaultValue=30");
        }
    }

    private static RuntimeException throwRuntime(Throwable throwable) {
        if (throwable instanceof RuntimeException) {
            throw (RuntimeException) throwable;
        }
        throw new RuntimeException(throwable);
    }
}
