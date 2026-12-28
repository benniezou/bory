package com.bory.web.controller.inv.stock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.bory.common.annotation.RateLimiter;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.dto.ReconcileAuditDetail;
import com.bory.inventory.domain.dto.ReconcileDiffItem;
import com.bory.inventory.domain.dto.ReconcileReport;
import com.bory.inventory.domain.dto.WarehouseRecheckResult;
import com.bory.inventory.service.IInventoryReconcileService;
import com.bory.inventory.service.ReconcileAuditRepository;

/**
 * 对账只读复核端点契约：最新/按日审计详情 + 按审计窗口的单仓重算。
 */
class InventoryReconcileEndpointContractTest
{
    private static final LocalDate DATE = LocalDate.of(2026, 12, 27);

    private static final Instant WINDOW_START = Instant.parse("2026-12-26T16:00:00Z");

    private static final Instant WINDOW_END = Instant.parse("2026-12-27T16:00:00Z");

    private ReconcileAuditRepository auditRepository;

    private IInventoryReconcileService reconcileService;

    private InventoryReconcileController controller;

    @BeforeEach
    void setUp()
    {
        auditRepository = mock(ReconcileAuditRepository.class);
        reconcileService = mock(IInventoryReconcileService.class);
        controller = new InventoryReconcileController();
        ReflectionTestUtils.setField(controller, "auditRepository", auditRepository);
        ReflectionTestUtils.setField(controller, "reconcileService", reconcileService);
    }

    @Test
    void endpointsUseReadOnlyStyleMappingAndReconcilePermission() throws Exception
    {
        RequestMapping requestMapping = InventoryReconcileController.class.getAnnotation(RequestMapping.class);
        assertNotNull(requestMapping, "Controller 需声明 @RequestMapping");
        assertTrue(Arrays.asList(requestMapping.value()).contains("/inv/reconcile"),
                "对账复核端点挂在 /inv/reconcile 下：" + Arrays.toString(requestMapping.value()));

        assertReadEndpoint("latest", "/latest", new Class<?>[0]);
        assertReadEndpoint("auditByDate", "/audit", new Class<?>[] { LocalDate.class });
        assertReadEndpoint("recheckWarehouse", "/recheck", new Class<?>[] { LocalDate.class, Long.class });
    }

    @Test
    void latestReturnsAuditDetail()
    {
        ReconcileAuditDetail detail = detail(DATE, WINDOW_START, WINDOW_END,
                new ReconcileReport("REC-1", WINDOW_START, WINDOW_END, Instant.parse("2026-12-28T01:10:30Z"),
                        1, 1, 0, true, true, List.of(), List.of()));
        when(auditRepository.findLatest(ReconcileAuditRepository.WINDOW_TYPE_DAILY)).thenReturn(detail);

        AjaxResult response = controller.latest();

        assertEquals(detail, response.get(AjaxResult.DATA_TAG));
        verify(auditRepository).findLatest(ReconcileAuditRepository.WINDOW_TYPE_DAILY);
    }

    @Test
    void auditByDateReturnsNullPayloadWhenNoAuditExists()
    {
        when(auditRepository.findByDate(DATE, ReconcileAuditRepository.WINDOW_TYPE_DAILY)).thenReturn(null);

        AjaxResult response = controller.auditByDate(DATE);

        assertEquals(200, response.get(AjaxResult.CODE_TAG));
        assertFalse(response.containsKey(AjaxResult.DATA_TAG));
        verify(auditRepository).findByDate(DATE, ReconcileAuditRepository.WINDOW_TYPE_DAILY);
    }

    @Test
    void recheckUnlistedWarehouseUsesAuditWindowAndReportsMismatch()
    {
        ReconcileAuditDetail detail = detail(DATE, WINDOW_START, WINDOW_END, null);
        ReconcileDiffItem diff = new ReconcileDiffItem("BALANCE_MISMATCH", "STOCK_RECEIPT", 11L, 101L, 201L,
                new BigDecimal("10.000000"), new BigDecimal("9.500000"), new BigDecimal("-0.500000"),
                "库存余额与最新流水不一致");
        when(auditRepository.findByDate(DATE, ReconcileAuditRepository.WINDOW_TYPE_DAILY)).thenReturn(detail);
        when(reconcileService.reconcileSingleWarehouse(201L, WINDOW_START, WINDOW_END)).thenReturn(List.of(diff));

        AjaxResult response = controller.recheckWarehouse(DATE, 201L);

        WarehouseRecheckResult result = (WarehouseRecheckResult) response.get(AjaxResult.DATA_TAG);
        assertNotNull(result);
        assertEquals(DATE, result.reconcileDate());
        assertEquals(201L, result.warehouseId());
        assertEquals(WINDOW_START, result.windowStart());
        assertEquals(WINDOW_END, result.windowEnd());
        assertEquals(1, result.itemCount());
        assertFalse(result.matched());
        assertEquals(List.of(diff), result.items());
        verify(reconcileService).reconcileSingleWarehouse(201L, WINDOW_START, WINDOW_END);
    }

    @Test
    void recheckReportsMatchedWhenNoDiffFound()
    {
        ReconcileAuditDetail detail = detail(DATE, WINDOW_START, WINDOW_END, null);
        when(auditRepository.findByDate(DATE, ReconcileAuditRepository.WINDOW_TYPE_DAILY)).thenReturn(detail);
        when(reconcileService.reconcileSingleWarehouse(201L, WINDOW_START, WINDOW_END)).thenReturn(List.of());

        AjaxResult response = controller.recheckWarehouse(DATE, 201L);

        WarehouseRecheckResult result = (WarehouseRecheckResult) response.get(AjaxResult.DATA_TAG);
        assertNotNull(result);
        assertEquals(0, result.itemCount());
        assertTrue(result.matched());
        assertTrue(result.items().isEmpty());
    }

    @Test
    void recheckRejectsMissingAuditRecord()
    {
        when(auditRepository.findByDate(DATE, ReconcileAuditRepository.WINDOW_TYPE_DAILY)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> controller.recheckWarehouse(DATE, 201L));

        assertTrue(ex.getMessage().contains("对账审计"), ex.getMessage());
        verifyNoInteractions(reconcileService);
    }

    @Test
    void recheckRejectsMissingAuditWindow()
    {
        when(auditRepository.findByDate(DATE, ReconcileAuditRepository.WINDOW_TYPE_DAILY))
                .thenReturn(detail(DATE, null, null, null));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> controller.recheckWarehouse(DATE, 201L));

        assertTrue(ex.getMessage().contains("窗口"), ex.getMessage());
        verifyNoInteractions(reconcileService);
    }

    @Test
    void recheckRejectsInvalidWarehouseId()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> controller.recheckWarehouse(DATE, 0L));

        assertTrue(ex.getMessage().contains("仓库"), ex.getMessage());
        verifyNoInteractions(auditRepository, reconcileService);
    }

    private void assertReadEndpoint(String methodName, String path, Class<?>[] parameterTypes) throws Exception
    {
        Method method = InventoryReconcileController.class.getMethod(methodName, parameterTypes);

        GetMapping getMapping = method.getAnnotation(GetMapping.class);
        assertNotNull(getMapping, methodName + " 须为只读 GET 端点");
        assertTrue(Arrays.asList(getMapping.value()).contains(path),
                methodName + " 路径须为 " + path + "：" + Arrays.toString(getMapping.value()));

        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize, methodName + " 必须有权限校验");
        assertEquals("@ss.hasPermi('inventory:reconcile:view')", preAuthorize.value());

        assertNotNull(method.getAnnotation(RateLimiter.class), methodName + " 须加限流防止重复重算拖库");

        for (int i = 0; i < parameterTypes.length; i++)
        {
            RequestParam requestParam = method.getParameters()[i].getAnnotation(RequestParam.class);
            assertNotNull(requestParam, methodName + " 的第 " + (i + 1) + " 个参数须绑定 @RequestParam");
            if (parameterTypes[i] == LocalDate.class)
            {
                DateTimeFormat format = method.getParameters()[i].getAnnotation(DateTimeFormat.class);
                assertNotNull(format, methodName + " 日期参数须声明 ISO 日期格式");
                assertEquals(DateTimeFormat.ISO.DATE, format.iso());
            }
        }
    }

    private static ReconcileAuditDetail detail(LocalDate date, Instant start, Instant end, ReconcileReport report)
    {
        return new ReconcileAuditDetail(9001L, date, ReconcileAuditRepository.WINDOW_TYPE_DAILY, start, end,
                ReconcileAuditRepository.STATUS_SUCCESS, "REC-1", 0, true, null,
                Instant.parse("2026-12-28T01:10:00Z"), Instant.parse("2026-12-28T01:10:30Z"), report);
    }
}
