package com.bory.gad.vehicle.cost;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.cost.constants.VehicleExpenseConstants;
import com.bory.gad.vehicle.cost.domain.VehicleExpense;
import com.bory.gad.vehicle.cost.domain.VehicleExpenseSyncLog;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseSyncLogQuery;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseSyncResultRequest;
import com.bory.gad.vehicle.cost.service.impl.VehicleExpenseServiceImpl;
import com.bory.gad.vehicle.cost.service.impl.VehicleExpenseTxService;
import com.bory.gad.vehicle.cost.vo.VehicleExpenseSyncLogVO;
import com.bory.gad.vehicle.history.service.IVehicleHistoryService;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 车辆费用 GAD-10 归集交接：回执登记（SUCCESS 必填目标ID、FAILED 可选）、已成功/已冲回/关联费用取消拒绝、
 * 交接记录分页查询与公司隔离。
 */
class VehicleExpenseSyncGuardTest extends VehicleCostGuardTestBase {

    private VehicleExpenseTxService txService;

    private VehicleMapper vehicleMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private IVehicleHistoryService historyService;

    private VehicleExpenseServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(VehicleExpenseTxService.class);
        vehicleMapper = mock(VehicleMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        historyService = mock(IVehicleHistoryService.class);
        service = new VehicleExpenseServiceImpl(txService, vehicleMapper, idempotencyGuard,
                companyScopeResolver, numberGenerator, historyService);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private VehicleExpenseSyncLog syncLog(long id, String status) {
        VehicleExpenseSyncLog log = new VehicleExpenseSyncLog();
        log.setId(id);
        log.setCompanyId(1L);
        log.setSourceType(VehicleExpenseConstants.SYNC_SOURCE_VEHICLE_EXPENSE);
        log.setSourceId(10L);
        log.setSyncKey("VEHICLE_EXPENSE:GAD-VEX-000001");
        log.setTargetModule(VehicleExpenseConstants.SYNC_TARGET_MODULE);
        log.setPayloadSnapshot("{\"id\":10}");
        log.setSyncStatus(status);
        log.setAttemptCount(0);
        return log;
    }

    private VehicleExpense expense(long id, String status, String collectStatus) {
        VehicleExpense expense = new VehicleExpense();
        expense.setId(id);
        expense.setCompanyId(1L);
        expense.setSiteId(3L);
        expense.setExpenseNo("GAD-VEX-000001");
        expense.setVehicleId(5L);
        expense.setExpenseType("FUEL");
        expense.setExpenseDate(LocalDate.of(2026, 2, 1));
        expense.setExpenseDescription("加注95号汽油");
        expense.setAmount(new BigDecimal("420.50"));
        expense.setCurrencyCode("CNY");
        expense.setStatus(status);
        expense.setGad10CollectStatus(collectStatus);
        return expense;
    }

    private VehicleExpenseSyncResultRequest result(String status, Long targetRecordId, String message) {
        VehicleExpenseSyncResultRequest request = new VehicleExpenseSyncResultRequest();
        request.setSyncStatus(status);
        request.setTargetRecordId(targetRecordId);
        request.setResultMessage(message);
        return request;
    }

    @Test
    void markSyncResult_validatesStatusAndTargetRecordId() {
        assertTrue(assertThrows(ServiceException.class,
                        () -> service.markSyncResult(1L, 30L, result(null, null, null), "k"))
                .getMessage().contains("归集结果状态不能为空"));
        assertTrue(assertThrows(ServiceException.class,
                        () -> service.markSyncResult(1L, 30L, result("BAD", null, null), "k"))
                .getMessage().contains("归集结果状态不正确，仅支持 SUCCESS/FAILED"));
        assertTrue(assertThrows(ServiceException.class,
                        () -> service.markSyncResult(1L, 30L, result("success", null, "ok"), "k"))
                .getMessage().contains("目标费用记录ID不能为空"));
        assertTrue(assertThrows(ServiceException.class,
                        () -> service.markSyncResult(1L, 30L, null, "k"))
                .getMessage().contains("请求体不能为空"));
        assertTrue(assertThrows(ServiceException.class,
                        () -> service.markSyncResult(1L, null, result("FAILED", null, null), "k"))
                .getMessage().contains("归集交接记录ID不能为空"));
        verify(txService, never()).markSyncResult(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void markSyncResult_rejectsMissingOrClosedLogOrCancelledExpense() {
        VehicleExpenseSyncResultRequest request = result("FAILED", null, "GAD-10 不可用");
        when(txService.selectSyncLogInCompany(1L, 30L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.markSyncResult(1L, 30L, request, "k"))
                .getMessage().contains("归集交接记录不存在或无权访问"));

        when(txService.selectSyncLogInCompany(1L, 31L))
                .thenReturn(syncLog(31L, VehicleExpenseConstants.SYNC_STATUS_SUCCESS));
        assertTrue(assertThrows(ServiceException.class, () -> service.markSyncResult(1L, 31L, request, "k"))
                .getMessage().contains("归集已成功，不可重复登记结果"));

        when(txService.selectSyncLogInCompany(1L, 32L))
                .thenReturn(syncLog(32L, VehicleExpenseConstants.SYNC_STATUS_REVERSED));
        assertTrue(assertThrows(ServiceException.class, () -> service.markSyncResult(1L, 32L, request, "k"))
                .getMessage().contains("当前归集状态不可登记结果：REVERSED"));

        when(txService.selectSyncLogInCompany(1L, 33L))
                .thenReturn(syncLog(33L, VehicleExpenseConstants.SYNC_STATUS_PENDING));
        when(txService.selectInCompany(1L, 10L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.markSyncResult(1L, 33L, request, "k"))
                .getMessage().contains("关联车辆费用不存在或无权访问"));

        when(txService.selectInCompany(1L, 10L))
                .thenReturn(expense(10L, VehicleExpenseConstants.STATUS_CANCELLED,
                        VehicleExpenseConstants.COLLECT_REVERSED));
        assertTrue(assertThrows(ServiceException.class, () -> service.markSyncResult(1L, 33L, request, "k"))
                .getMessage().contains("关联费用已取消或归集已冲回，不可登记归集结果"));
        verify(txService, never()).markSyncResult(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void markSyncResult_successDelegatesWithExpense() {
        VehicleExpenseSyncLog log = syncLog(30L, VehicleExpenseConstants.SYNC_STATUS_PENDING);
        when(txService.selectSyncLogInCompany(1L, 30L)).thenReturn(log);
        VehicleExpense confirmed = expense(10L, VehicleExpenseConstants.STATUS_CONFIRMED,
                VehicleExpenseConstants.COLLECT_PENDING);
        when(txService.selectInCompany(1L, 10L)).thenReturn(confirmed);

        service.markSyncResult(1L, 30L, result("success", 900L, " 已生成费用单 "), "k");

        verify(txService).markSyncResult(eq(1L), eq(log), eq(VehicleExpenseConstants.SYNC_STATUS_SUCCESS),
                eq(900L), eq("已生成费用单"), eq(confirmed), eq(operator), eq("k"), anyString());
    }

    @Test
    void markSyncResult_failedAllowsNullTargetAndReplayShortCircuits() {
        VehicleExpenseSyncLog log = syncLog(30L, VehicleExpenseConstants.SYNC_STATUS_FAILED);
        when(txService.selectSyncLogInCompany(1L, 30L)).thenReturn(log);
        VehicleExpense confirmed = expense(10L, VehicleExpenseConstants.STATUS_CONFIRMED,
                VehicleExpenseConstants.COLLECT_FAILED);
        when(txService.selectInCompany(1L, 10L)).thenReturn(confirmed);

        service.markSyncResult(1L, 30L, result("FAILED", null, "重试失败"), "k");

        verify(txService).markSyncResult(eq(1L), eq(log), eq(VehicleExpenseConstants.SYNC_STATUS_FAILED),
                eq(null), eq("重试失败"), eq(confirmed), eq(operator), eq("k"), anyString());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(30L);
        clearInvocations(txService);
        service.markSyncResult(1L, 30L, result("SUCCESS", 901L, "ok"), "k");
        verify(txService, never()).selectSyncLogInCompany(any(), any());
    }

    @Test
    void syncLogsPage_filtersAndMapsAttemptCount() {
        assertTrue(assertThrows(ServiceException.class, () -> service.syncLogsPage(null))
                .getMessage().contains("查询条件不能为空"));
        assertTrue(assertThrows(ServiceException.class,
                        () -> service.syncLogsPage(new VehicleExpenseSyncLogQuery()))
                .getMessage().contains("缺少公司ID"));

        VehicleExpenseSyncLog log = syncLog(30L, VehicleExpenseConstants.SYNC_STATUS_SUCCESS);
        log.setAttemptCount(2);
        log.setTargetRecordId(900L);
        log.setResultMessage("已生成费用单");
        log.setLastAttemptAt(LocalDateTime.of(2026, 2, 2, 9, 30));
        log.setCreatedAt(LocalDateTime.of(2026, 2, 2, 9, 0));
        Page<VehicleExpenseSyncLog> page = new Page<>(1, 10, 1);
        page.setRecords(Collections.singletonList(log));
        when(txService.selectSyncLogPage(any(), any())).thenReturn(page);

        VehicleExpenseSyncLogQuery query = new VehicleExpenseSyncLogQuery();
        query.setCompanyId(1L);
        query.setSourceId(10L);
        query.setSyncStatus("success");
        var result = service.syncLogsPage(query);

        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        VehicleExpenseSyncLogVO vo = result.getRecords().get(0);
        assertEquals("30", vo.getId());
        assertEquals("10", vo.getSourceId());
        assertEquals("SUCCESS", vo.getSyncStatus());
        assertEquals(2, vo.getAttemptCount());
        assertEquals("900", vo.getTargetRecordId());
        assertEquals("2026-02-02 09:30:00", vo.getLastAttemptAt());
        assertEquals("已生成费用单", vo.getResultMessage());
    }
}
