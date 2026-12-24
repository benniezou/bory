package com.bory.gad.c04;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.gad.common.support.OperatorContext;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.dao.DuplicateKeyException;

import java.util.ArrayList;
import java.util.List;

import static com.bory.gad.c04.GadC04TestSupport.assertWarn;
import static com.bory.gad.c04.GadC04TestSupport.capture;
import static com.bory.gad.c04.GadC04TestSupport.defaultValue;
import static com.bory.gad.c04.GadC04TestSupport.getProperty;
import static com.bory.gad.c04.GadC04TestSupport.installDefaultMock;
import static com.bory.gad.c04.GadC04TestSupport.installMock;
import static com.bory.gad.c04.GadC04TestSupport.invoke;
import static com.bory.gad.c04.GadC04TestSupport.initTableInfo;
import static com.bory.gad.c04.GadC04TestSupport.mockWith;
import static com.bory.gad.c04.GadC04TestSupport.newDomain;
import static com.bory.gad.c04.GadC04TestSupport.newWithMockDeps;
import static com.bory.gad.c04.GadC04TestSupport.setProperty;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

class GadC04AffairAssetCanteenTest {

    @BeforeAll
    static void initMybatisLambdaCache() {
        initTableInfo(entityClass("com.bory.gad.canteen.meal.domain.CanteenMealImportBatch"));
        initTableInfo(entityClass("com.bory.gad.canteen.meal.domain.CanteenMealImportLine"));
        initTableInfo(entityClass("com.bory.gad.canteen.meal.domain.CanteenMealRecord"));
        initTableInfo(entityClass("com.bory.gad.affair.seal.domain.SealApplication"));
    }

    private static Class<?> entityClass(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @Test
    void affairInspectionRecordHistoryFailureKeepsMainFlowAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.affair.inspection.service.impl.InspectionRecordServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        installMock(svc, "historyService", inv ->
                "record".equals(inv.getMethod().getName())
                        ? throwRuntime(new RuntimeException("history-fail"))
                        : defaultValue(inv));
        Object operator = operator(1L);
        Object after = newDomain("com.bory.gad.affair.inspection.domain.InspectionRecord");
        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            invoke(svc, "recordHistory", 22L, "CREATE", null, after, "reason", operator);
            assertWarn(logs, "巡检记录业务历史记录失败，不阻断主流程", RuntimeException.class,
                    "recordId=22", "changeType=CREATE");
        }
    }

    @Test
    void affairInspectionRectificationHistoryFailureKeepsMainFlowAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.affair.inspection.service.impl.InspectionRectificationServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        installMock(svc, "historyService", inv ->
                "record".equals(inv.getMethod().getName())
                        ? throwRuntime(new RuntimeException("history-fail"))
                        : defaultValue(inv));
        Object operator = operator(1L);
        Object after = newDomain("com.bory.gad.affair.inspection.domain.InspectionRectification");
        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            invoke(svc, "recordHistory", 33L, "UPDATE", null, after, "reason", operator);
            assertWarn(logs, "巡检整改业务历史记录失败，不阻断主流程", RuntimeException.class,
                    "rectificationId=33", "changeType=UPDATE");
        }
    }

    @Test
    void affairSealApplicationHistoryReadsStatusLogByApplicationKey() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.affair.seal.service.impl.SealApplicationServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        Object app = newDomain("com.bory.gad.affair.seal.domain.SealApplication");
        setProperty(app, "id", 44L);
        installMock(svc, "applicationMapper", inv ->
                "selectOne".equals(inv.getMethod().getName()) ? app : defaultValue(inv));

        Object row = newDomain("com.bory.gad.common.domain.StatusLog");
        setProperty(row, "id", 7L);
        setProperty(row, "businessType", "GAD_SEAL_APPLICATION");
        setProperty(row, "businessId", 44L);
        setProperty(row, "fromStatus", "DRAFT");
        setProperty(row, "toStatus", "PENDING_USE");
        setProperty(row, "actionCode", "REGISTER");
        setProperty(row, "reason", "登记用印");
        List<Object> queryArgs = new ArrayList<>();
        installMock(svc, "historyQueryMapper", inv -> {
            if ("selectByBusiness".equals(inv.getMethod().getName())) {
                queryArgs.add(inv.getArgument(0));
                queryArgs.add(inv.getArgument(1));
                return List.of(row);
            }
            return defaultValue(inv);
        });

        Object result = invoke(svc, "history", 44L);
        List<?> records = (List<?>) result;
        assertEquals(1, records.size());
        assertEquals("GAD_SEAL_APPLICATION", queryArgs.get(0), "用印历史必须按申请业务键查 gad_status_log");
        assertEquals(44L, queryArgs.get(1));
        Object vo = records.get(0);
        assertEquals("DRAFT", getProperty(vo, "fromStatus"));
        assertEquals("PENDING_USE", getProperty(vo, "toStatus"));
        assertEquals("REGISTER", getProperty(vo, "actionCode"));
        assertEquals("登记用印", getProperty(vo, "reason"));
    }

    @Test
    void assetAuditSupportFallsBackAndLogsAllThreeSecurityFailures() throws Exception {
        Class<?> supportType = Class.forName("com.bory.gad.asset.service.impl.AssetAuditSupport");
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(supportType)) {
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
        Class<?> serviceType = Class.forName("com.bory.gad.asset.service.impl.AssetInfoServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        installMock(svc, "categoryMapper", inv ->
                "selectList".equals(inv.getMethod().getName()) ? new ArrayList<>() : defaultValue(inv));
        installMock(svc, "orgReadService", inv ->
                "listAll".equals(inv.getMethod().getName()) ? new ArrayList<>() : defaultValue(inv));
        installMock(svc, "userMapper", inv ->
                "selectList".equals(inv.getMethod().getName()) ? new ArrayList<>() : defaultValue(inv));
        installMock(svc, "siteMapper", inv ->
                "selectList".equals(inv.getMethod().getName()) ? new ArrayList<>() : defaultValue(inv));
        installMock(svc, "transactionManager", inv ->
                "getTransaction".equals(inv.getMethod().getName())
                        ? throwRuntime(new IllegalStateException("tx-boom"))
                        : defaultValue(inv));

        Object row = newDomain("com.bory.gad.asset.domain.vo.AssetInfoExcelVO");
        setProperty(row, "assetCode", "A001");
        setProperty(row, "assetName", "资产A");

        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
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
        Class<?> serviceType = Class.forName("com.bory.gad.asset.service.impl.AssetItArchiveServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        Object asset = newDomain("com.bory.gad.asset.domain.AssetInfo");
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

        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            Object result = invoke(svc, "importAssets", "COMPUTER", List.of(1L));
            assertEquals(0, getProperty(result, "successCount"));
            assertEquals(1, getProperty(result, "skipCount"));
            assertWarn(logs, "IT档案归档并发重复引入降级跳过", DuplicateKeyException.class,
                    "assetId=1", "assetCode=AST001", "itType=COMPUTER");
        }
    }

    @Test
    void assetDepreciationWatchdogNonNumericConfigFallsBackAndLogsCause() throws Exception {
        Class<?> taskType = Class.forName("com.bory.gad.asset.task.AssetDepreciationWatchdogTask");
        Object svc = newWithMockDeps(taskType);
        installMock(svc, "configService", inv ->
                "selectConfigByKey".equals(inv.getMethod().getName()) ? "abc" : defaultValue(inv));
        try (GadC04TestSupport.LogCapture logs = capture(taskType)) {
            Object minutes = invoke(svc, "staleMinutes");
            assertEquals(30, minutes);
            assertWarn(logs, "折旧看门狗超时阈值配置非数字", NumberFormatException.class,
                    "key=asset.depreciation.staleMinutes", "defaultValue=30");
        }
    }

    @Test
    void canteenImportPrecheckParseFailureReturnsInvalidAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.canteen.meal.service.impl.CanteenMealImportBatchServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        Object batch = newDomain("com.bory.gad.canteen.meal.domain.CanteenMealImportBatch");
        setProperty(batch, "id", 7L);
        setProperty(batch, "canteenId", 9L);
        Object line = newDomain("com.bory.gad.canteen.meal.domain.CanteenMealImportLine");
        setProperty(line, "id", 8L);
        setProperty(line, "lineStatus", "PENDING");
        setProperty(line, "sourceSnapshot", "{bad");
        setProperty(line, "sourceRecordNo", "EXT-1");

        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            Object outcome = invoke(svc, "evaluateLine", batch, line);
            assertEquals("INVALID", getProperty(outcome, "lineStatus"));
            assertEquals(8L, getProperty(outcome, "lineId"));
            assertWarn(logs, "就餐导入明细预检失败", ServiceException.class,
                    "batchId=7", "lineId=8");
        }
    }

    @Test
    void canteenImportProcessInvalidNormalizedSnapshotLogsCause() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.canteen.meal.service.impl.CanteenMealImportBatchTxService");
        Object svc = newWithMockDeps(serviceType);
        installMock(svc, "batchMapper", inv ->
                "update".equals(inv.getMethod().getName()) ? 1 : defaultValue(inv));
        installMock(svc, "lineMapper", inv ->
                "update".equals(inv.getMethod().getName()) ? 1 : defaultValue(inv));

        Object batch = canteenBatch();
        Object line = canteenLine();
        setProperty(line, "normalizedSnapshot", "not-json");

        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            Object summary = invoke(svc, "process", batch, List.of(line), "reason",
                    operator(1L), "key", "fp");
            assertEquals(1, getProperty(summary, "totalCount"));
            assertEquals(0, getProperty(summary, "successCount"));
            assertEquals(1, getProperty(summary, "failureCount"));
            assertEquals("FAILED", getProperty(summary, "batchStatus"));
            assertWarn(logs, "就餐导入明细标准化快照解析失败", ServiceException.class,
                    "batchId=7", "lineId=8");
        }
    }

    @Test
    void canteenImportProcessSubsidyCalculateFailureLogsCause() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.canteen.meal.service.impl.CanteenMealImportBatchTxService");
        Object svc = newWithMockDeps(serviceType);
        installMock(svc, "batchMapper", inv ->
                "update".equals(inv.getMethod().getName()) ? 1 : defaultValue(inv));
        installMock(svc, "lineMapper", inv ->
                "update".equals(inv.getMethod().getName()) ? 1 : defaultValue(inv));
        installMock(svc, "recordMapper", inv ->
                "selectList".equals(inv.getMethod().getName()) ? new ArrayList<>() : defaultValue(inv));
        installMock(svc, "subsidyCalculator", inv ->
                "calculate".equals(inv.getMethod().getName())
                        ? throwRuntime(new ServiceException("资格无效"))
                        : defaultValue(inv));

        Object batch = canteenBatch();
        Object line = canteenLine();

        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            Object summary = invoke(svc, "process", batch, List.of(line), "reason",
                    operator(1L), "key", "fp");
            assertEquals(1, getProperty(summary, "failureCount"));
            assertEquals("FAILED", getProperty(summary, "batchStatus"));
            assertWarn(logs, "就餐导入明细补助计算失败", ServiceException.class,
                    "batchId=7", "lineId=8", "canteenId=9");
        }
    }

    @Test
    void canteenImportProcessDuplicateRecordKeyLogsCause() throws Exception {
        Class<?> serviceType = Class.forName(
                "com.bory.gad.canteen.meal.service.impl.CanteenMealImportBatchTxService");
        Object svc = newWithMockDeps(serviceType);
        installMock(svc, "batchMapper", inv ->
                "update".equals(inv.getMethod().getName()) ? 1 : defaultValue(inv));
        installMock(svc, "lineMapper", inv ->
                "update".equals(inv.getMethod().getName()) ? 1 : defaultValue(inv));
        installMock(svc, "recordMapper", inv -> {
            String name = inv.getMethod().getName();
            if ("selectList".equals(name)) {
                return new ArrayList<>();
            }
            if ("insert".equals(name)) {
                return throwRuntime(new DuplicateKeyException("uk_meal_record"));
            }
            return defaultValue(inv);
        });
        Object calculation = newDomain(
                "com.bory.gad.canteen.meal.service.impl.CanteenMealSubsidyCalculator$Result");
        installMock(svc, "subsidyCalculator", inv ->
                "calculate".equals(inv.getMethod().getName()) ? calculation : defaultValue(inv));
        installMock(svc, "numberGenerator", inv ->
                "next".equals(inv.getMethod().getName()) ? "R-1" : defaultValue(inv));

        Object batch = canteenBatch();
        Object line = canteenLine();

        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            Object summary = invoke(svc, "process", batch, List.of(line), "reason",
                    operator(1L), "key", "fp");
            assertEquals(1, getProperty(summary, "failureCount"));
            assertEquals("FAILED", getProperty(summary, "batchStatus"));
            assertWarn(logs, "就餐记录唯一键冲突，转重复校验", DuplicateKeyException.class,
                    "batchId=7", "lineId=8");
        }
    }

    @Test
    void operatorContextUsernameFailureFallsBackAndLogsCause() throws Exception {
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             GadC04TestSupport.LogCapture logs = capture(OperatorContext.class)) {
            security.when(SecurityUtils::getUserId).thenReturn(5L);
            security.when(SecurityUtils::getUsername)
                    .thenThrow(new IllegalArgumentException("no-name"));

            OperatorContext context = OperatorContext.current();
            assertEquals(5L, getProperty(context, "operatorId"));
            assertEquals("user-5", getProperty(context, "operatorName"));
            assertWarn(logs, "获取当前登录用户名失败，使用 user-5 兜底", IllegalArgumentException.class,
                    "operatorId=5");
        }
    }

    @Test
    void eamEquipmentImportDuplicateKeyDegradesToSkipAndLogsCause() throws Exception {
        Class<?> serviceType = Class.forName("com.bory.gad.eam.service.impl.EamEquipmentServiceImpl");
        Object svc = newWithMockDeps(serviceType);
        Object asset = newDomain("com.bory.gad.asset.domain.AssetInfo");
        setProperty(asset, "id", 2L);
        setProperty(asset, "assetCode", "AST002");
        setProperty(asset, "assetName", "设备A");
        setProperty(asset, "categoryId", 4L);
        setProperty(asset, "assetStatus", "IDLE");
        Object category = newDomain("com.bory.gad.asset.domain.AssetCategory");
        setProperty(category, "id", 4L);
        setProperty(category, "categoryCode", "B01");
        setProperty(category, "categoryName", "设备类");

        installMock(svc, "assetInfoMapper", inv ->
                "selectById".equals(inv.getMethod().getName()) ? asset : defaultValue(inv));
        installMock(svc, "assetCategoryMapper", inv ->
                "selectById".equals(inv.getMethod().getName()) ? category : defaultValue(inv));
        installMock(svc, "equipmentMapper", inv -> {
            String name = inv.getMethod().getName();
            if ("selectCount".equals(name)) {
                return 0L;
            }
            if ("insert".equals(name)) {
                return throwRuntime(new DuplicateKeyException("uk_equipment_code_active"));
            }
            return defaultValue(inv);
        });
        installDefaultMock(svc, "assetEquipmentInfoMapper");
        installMock(svc, "businessNumberService", inv ->
                "generate".equals(inv.getMethod().getName()) ? "EQ-001" : defaultValue(inv));

        try (GadC04TestSupport.LogCapture logs = capture(serviceType)) {
            Object result = invoke(svc, "importEquipments", List.of(2L));
            assertEquals(0, getProperty(result, "successCount"));
            assertEquals(1, getProperty(result, "skipCount"));
            assertWarn(logs, "设备引入唯一键冲突降级跳过", DuplicateKeyException.class,
                    "assetId=2", "assetCode=AST002",
                    "reason=设备编号在本公司内重复（取号异常，请排查编号规则）");
        }
    }

    private static RuntimeException throwRuntime(Throwable throwable) {
        if (throwable instanceof RuntimeException) {
            throw (RuntimeException) throwable;
        }
        throw new RuntimeException(throwable);
    }

    private static Object operator(long operatorId) {
        return mockWith(OperatorContext.class, inv ->
                "getOperatorId".equals(inv.getMethod().getName()) ? operatorId : defaultValue(inv));
    }

    private static Object canteenBatch() throws Exception {
        Object batch = newDomain("com.bory.gad.canteen.meal.domain.CanteenMealImportBatch");
        setProperty(batch, "id", 7L);
        setProperty(batch, "canteenId", 9L);
        return batch;
    }

    private static Object canteenLine() throws Exception {
        Object line = newDomain("com.bory.gad.canteen.meal.domain.CanteenMealImportLine");
        setProperty(line, "id", 8L);
        setProperty(line, "lineStatus", "VALID");
        setProperty(line, "sourceRecordNo", "EXT-1");
        setProperty(line, "normalizedSnapshot",
                "{\"mealPeriodId\":1,\"mealAt\":\"2026-12-18 12:00:00\",\"quantity\":\"1\","
                        + "\"grossAmount\":\"10\",\"externalRecordNo\":\"EXT-1\"}");
        return line;
    }
}
