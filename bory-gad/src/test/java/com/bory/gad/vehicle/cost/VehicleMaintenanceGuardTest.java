package com.bory.gad.vehicle.cost;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.cost.constants.VehicleMaintenanceConstants;
import com.bory.gad.vehicle.cost.domain.VehicleMaintenance;
import com.bory.gad.vehicle.cost.domain.VehicleMaintenanceLine;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceActionRequest;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceFinishRequest;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceLineInput;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceLineRequest;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceQuery;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceStartRequest;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceUpsertRequest;
import com.bory.gad.vehicle.cost.service.impl.VehicleMaintenanceServiceImpl;
import com.bory.gad.vehicle.cost.service.impl.VehicleMaintenanceTxService;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.history.service.IVehicleHistoryService;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 车辆维修保养单：REGISTERED 默认值/来源缺省 MANUAL、车辆可用性校验、明细行金额汇总与行号唯一、
 * 状态机（确认/开始/完工/验收角色分离/取消）、幂等重放与公司隔离。
 */
class VehicleMaintenanceGuardTest extends VehicleCostGuardTestBase {

    private VehicleMaintenanceTxService txService;

    private VehicleMapper vehicleMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private IVehicleHistoryService historyService;

    private VehicleMaintenanceServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(VehicleMaintenanceTxService.class);
        vehicleMapper = mock(VehicleMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        historyService = mock(IVehicleHistoryService.class);
        service = new VehicleMaintenanceServiceImpl(txService, vehicleMapper, idempotencyGuard,
                companyScopeResolver, numberGenerator, historyService);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(anyString(), any())).thenReturn("GAD-VMT-000001");
        when(vehicleMapper.selectById(5L)).thenReturn(vehicle(5L, 1L, "IDLE", "0"));
    }

    private Vehicle vehicle(long id, long companyId, String status, String delFlag) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(id);
        vehicle.setCompanyId(companyId);
        vehicle.setVehicleStatus(status);
        vehicle.setDelFlag(delFlag);
        return vehicle;
    }

    private VehicleMaintenanceUpsertRequest request() {
        VehicleMaintenanceUpsertRequest request = new VehicleMaintenanceUpsertRequest();
        request.setCompanyId(1L);
        request.setSiteId(3L);
        request.setVehicleId(5L);
        request.setMaintenanceType("repair");
        request.setMaintenanceTitle("更换刹车片");
        request.setProblemDescription("刹车异响");
        request.setMaintenanceAmount(new BigDecimal("300.00"));
        request.setCurrencyCode("CNY");
        return request;
    }

    private VehicleMaintenance maintenance(long id, String status) {
        VehicleMaintenance record = new VehicleMaintenance();
        record.setId(id);
        record.setCompanyId(1L);
        record.setSiteId(3L);
        record.setMaintenanceNo("GAD-VMT-000001");
        record.setVehicleId(5L);
        record.setMaintenanceStatus(status);
        record.setMaintenanceAmount(new BigDecimal("99.00"));
        return record;
    }

    private VehicleMaintenanceLineInput line(int lineNo, String itemType, String itemName, String qty,
                                             String unitPrice, String lineAmount) {
        VehicleMaintenanceLineInput input = new VehicleMaintenanceLineInput();
        input.setLineNo(lineNo);
        input.setItemType(itemType);
        input.setItemName(itemName);
        input.setQuantity(new BigDecimal(qty));
        if (unitPrice != null) {
            input.setUnitPrice(new BigDecimal(unitPrice));
        }
        if (lineAmount != null) {
            input.setLineAmount(new BigDecimal(lineAmount));
        }
        return input;
    }

    @Test
    void create_defaultsRegisteredManualSourceAndHistory() {
        when(txService.create(any(VehicleMaintenance.class), eq(operator), eq("k"), anyString())).thenReturn(500L);

        String result = service.create(request(), "k");

        assertEquals("500", result);
        ArgumentCaptor<VehicleMaintenance> captor = ArgumentCaptor.forClass(VehicleMaintenance.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleMaintenance saved = captor.getValue();
        assertEquals(VehicleMaintenanceConstants.STATUS_REGISTERED, saved.getMaintenanceStatus());
        assertEquals(VehicleMaintenanceConstants.SOURCE_MANUAL, saved.getMaintenanceSource());
        assertEquals("REPAIR", saved.getMaintenanceType());
        assertEquals(1, saved.getVehicleUnavailable());
        assertEquals(2L, saved.getCreatedBy());
        assertEquals("GAD-VMT-000001", saved.getMaintenanceNo());
        verify(historyService).record(eq(1L), eq(VehicleMaintenanceConstants.HISTORY_BUSINESS_TYPE), eq(500L),
                eq("CREATE"), eq(null), anyString(), eq(null), eq(2L));
    }

    @Test
    void create_validatesTypeTitleVehicleAndAmounts() {
        VehicleMaintenanceUpsertRequest badType = request();
        badType.setMaintenanceType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badType, "k"))
                .getMessage().contains("维修类型不正确，仅支持 REPAIR/PREVENTIVE/EMERGENCY/OVERHAUL/OTHER"));

        VehicleMaintenanceUpsertRequest noTitle = request();
        noTitle.setMaintenanceTitle(" ");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noTitle, "k"))
                .getMessage().contains("维修保养主题不能为空"));

        VehicleMaintenanceUpsertRequest noSite = request();
        noSite.setSiteId(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noSite, "k"))
                .getMessage().contains("站点ID不能为空"));

        VehicleMaintenanceUpsertRequest badSource = request();
        badSource.setMaintenanceSource("UNKNOWN");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badSource, "k"))
                .getMessage().contains("维修来源不正确，仅支持 MANUAL/CHECK/FAULT/PLAN"));

        VehicleMaintenanceUpsertRequest badUnavailable = request();
        badUnavailable.setVehicleUnavailable(2);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badUnavailable, "k"))
                .getMessage().contains("维修期间是否停用车辆只能为 0 或 1"));

        VehicleMaintenanceUpsertRequest negativeAmount = request();
        negativeAmount.setMaintenanceAmount(new BigDecimal("-1"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(negativeAmount, "k"))
                .getMessage().contains("维修保养金额不能为负数"));

        VehicleMaintenanceUpsertRequest reversed = request();
        reversed.setActualStartAt(LocalDateTime.of(2026, 1, 2, 10, 0));
        reversed.setActualEndAt(LocalDateTime.of(2026, 1, 2, 9, 0));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(reversed, "k"))
                .getMessage().contains("实际完成时间不能早于实际开始时间"));

        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void create_rejectsDeletedForeignOrScrappedVehicle() {
        when(vehicleMapper.selectById(6L)).thenReturn(vehicle(6L, 1L, "IDLE", "2"));
        VehicleMaintenanceUpsertRequest deleted = request();
        deleted.setVehicleId(6L);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(deleted, "k"))
                .getMessage().contains("车辆不存在或已删除"));

        when(vehicleMapper.selectById(7L)).thenReturn(vehicle(7L, 9L, "IDLE", "0"));
        VehicleMaintenanceUpsertRequest foreign = request();
        foreign.setVehicleId(7L);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(foreign, "k"))
                .getMessage().contains("车辆不存在或无权访问"));

        when(vehicleMapper.selectById(8L)).thenReturn(vehicle(8L, 1L, "SCRAPPED", "0"));
        VehicleMaintenanceUpsertRequest scrapped = request();
        scrapped.setVehicleId(8L);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(scrapped, "k"))
                .getMessage().contains("车辆已报废，不能登记维修保养单"));

        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void update_blockedWhenStatusNotEditable() {
        VehicleMaintenanceUpsertRequest request = request();
        request.setId(10L);
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(maintenance(10L, VehicleMaintenanceConstants.STATUS_IN_PROGRESS));

        assertTrue(assertThrows(ServiceException.class, () -> service.update(request, "k"))
                .getMessage().contains("仅已登记或已确认的维修保养单可修改"));
        verify(txService, never()).updateEditable(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_succeedsWhenConfirmed() {
        VehicleMaintenance current = maintenance(10L, VehicleMaintenanceConstants.STATUS_CONFIRMED);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        VehicleMaintenanceUpsertRequest request = request();
        request.setId(10L);
        request.setMaintenanceTitle("更换刹车片及刹车油");

        service.update(request, "k");

        ArgumentCaptor<VehicleMaintenance> captor = ArgumentCaptor.forClass(VehicleMaintenance.class);
        verify(txService).updateEditable(eq(1L), eq(current), captor.capture(), eq(operator), eq("k"),
                anyString());
        assertEquals("更换刹车片及刹车油", captor.getValue().getMaintenanceTitle());
        assertEquals(10L, captor.getValue().getId());
    }

    @Test
    void replaceLines_sumsAmountsAndReplacesAllLines() {
        VehicleMaintenance current = maintenance(10L, VehicleMaintenanceConstants.STATUS_CONFIRMED);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        VehicleMaintenanceLineRequest request = new VehicleMaintenanceLineRequest();
        request.setLines(Arrays.asList(
                line(1, "part", "刹车片", "2", "50.25", null),
                line(2, "labor", "工时费", "1", null, "10.00")));

        service.replaceLines(1L, 10L, request, "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<VehicleMaintenanceLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<BigDecimal> amountCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(txService).replaceLines(eq(1L), eq(current), linesCaptor.capture(), amountCaptor.capture(),
                eq(operator), eq("k"), anyString());
        assertEquals(2, linesCaptor.getValue().size());
        assertEquals(new BigDecimal("100.50"), linesCaptor.getValue().get(0).getLineAmount());
        assertEquals("PART", linesCaptor.getValue().get(0).getItemType());
        assertEquals(new BigDecimal("10.00"), linesCaptor.getValue().get(1).getLineAmount());
        assertEquals(new BigDecimal("110.50"), amountCaptor.getValue());
    }

    @Test
    void replaceLines_validatesLineNoDuplicatesAndItemType() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(maintenance(10L, VehicleMaintenanceConstants.STATUS_REGISTERED));
        VehicleMaintenanceLineRequest duplicate = new VehicleMaintenanceLineRequest();
        duplicate.setLines(Arrays.asList(
                line(1, "PART", "刹车片", "2", "50.00", null),
                line(1, "LABOR", "工时费", "1", "10.00", null)));
        assertTrue(assertThrows(ServiceException.class, () -> service.replaceLines(1L, 10L, duplicate, "k"))
                .getMessage().contains("明细行号重复：1"));

        VehicleMaintenanceLineRequest badLineNo = new VehicleMaintenanceLineRequest();
        badLineNo.setLines(Collections.singletonList(line(0, "PART", "刹车片", "2", "50.00", null)));
        assertTrue(assertThrows(ServiceException.class, () -> service.replaceLines(1L, 10L, badLineNo, "k"))
                .getMessage().contains("明细行号必须大于 0"));

        VehicleMaintenanceLineRequest badType = new VehicleMaintenanceLineRequest();
        badType.setLines(Collections.singletonList(line(1, "BAD", "刹车片", "2", "50.00", null)));
        assertTrue(assertThrows(ServiceException.class, () -> service.replaceLines(1L, 10L, badType, "k"))
                .getMessage().contains("明细项目类型不正确，仅支持 REPAIR/PART/LABOR/INSPECTION/OTHER"));

        VehicleMaintenanceLineRequest negativeUnitPrice = new VehicleMaintenanceLineRequest();
        negativeUnitPrice.setLines(Collections.singletonList(line(1, "PART", "刹车片", "2", "-1", null)));
        assertTrue(assertThrows(ServiceException.class,
                        () -> service.replaceLines(1L, 10L, negativeUnitPrice, "k"))
                .getMessage().contains("明细单价不能为负数"));

        verify(txService, never()).replaceLines(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void replaceLines_emptyLinesKeepsExistingAmountAndBlockedWhenInProgress() {
        VehicleMaintenance registered = maintenance(10L, VehicleMaintenanceConstants.STATUS_REGISTERED);
        when(txService.selectInCompany(1L, 10L)).thenReturn(registered);

        service.replaceLines(1L, 10L, new VehicleMaintenanceLineRequest(), "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<VehicleMaintenanceLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<BigDecimal> amountCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(txService).replaceLines(eq(1L), eq(registered), linesCaptor.capture(), amountCaptor.capture(),
                eq(operator), eq("k"), anyString());
        assertTrue(linesCaptor.getValue().isEmpty());
        assertEquals(new BigDecimal("99.00"), amountCaptor.getValue());

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(maintenance(11L, VehicleMaintenanceConstants.STATUS_IN_PROGRESS));
        assertTrue(assertThrows(ServiceException.class,
                        () -> service.replaceLines(1L, 11L, new VehicleMaintenanceLineRequest(), "k"))
                .getMessage().contains("仅已登记或已确认的维修保养单可维护明细"));
    }

    @Test
    void confirm_requiresRegistered() {
        VehicleMaintenance registered = maintenance(10L, VehicleMaintenanceConstants.STATUS_REGISTERED);
        when(txService.selectInCompany(1L, 10L)).thenReturn(registered);

        service.confirm(1L, 10L, "k");

        ArgumentCaptor<VehicleMaintenance> captor = ArgumentCaptor.forClass(VehicleMaintenance.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleMaintenanceConstants.STATUS_REGISTERED),
                captor.capture(), eq(VehicleMaintenanceConstants.ACTION_CONFIRM), eq(null), eq(operator),
                eq("k"), anyString());
        assertEquals(VehicleMaintenanceConstants.STATUS_CONFIRMED, captor.getValue().getMaintenanceStatus());

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(maintenance(11L, VehicleMaintenanceConstants.STATUS_IN_PROGRESS));
        assertTrue(assertThrows(ServiceException.class, () -> service.confirm(1L, 11L, "k"))
                .getMessage().contains("仅已登记的维修保养单可确认"));
    }

    @Test
    void start_requiresConfirmedAndChecksActualEndAt() {
        VehicleMaintenance confirmed = maintenance(10L, VehicleMaintenanceConstants.STATUS_CONFIRMED);
        when(txService.selectInCompany(1L, 10L)).thenReturn(confirmed);
        VehicleMaintenanceStartRequest request = new VehicleMaintenanceStartRequest();
        request.setActualStartAt(LocalDateTime.of(2026, 1, 2, 10, 0));
        request.setReason("开始施工");

        service.start(1L, 10L, request, "k");

        ArgumentCaptor<VehicleMaintenance> captor = ArgumentCaptor.forClass(VehicleMaintenance.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleMaintenanceConstants.STATUS_CONFIRMED),
                captor.capture(), eq(VehicleMaintenanceConstants.ACTION_START), eq("开始施工"), eq(operator),
                eq("k"), anyString());
        assertEquals(VehicleMaintenanceConstants.STATUS_IN_PROGRESS, captor.getValue().getMaintenanceStatus());
        assertEquals(LocalDateTime.of(2026, 1, 2, 10, 0), captor.getValue().getActualStartAt());

        VehicleMaintenance late = maintenance(11L, VehicleMaintenanceConstants.STATUS_CONFIRMED);
        late.setActualEndAt(LocalDateTime.of(2026, 1, 2, 10, 0));
        when(txService.selectInCompany(1L, 11L)).thenReturn(late);
        VehicleMaintenanceStartRequest lateRequest = new VehicleMaintenanceStartRequest();
        lateRequest.setActualStartAt(LocalDateTime.of(2026, 1, 2, 11, 0));
        assertTrue(assertThrows(ServiceException.class, () -> service.start(1L, 11L, lateRequest, "k"))
                .getMessage().contains("实际开始时间不能晚于实际完成时间"));

        when(txService.selectInCompany(1L, 12L))
                .thenReturn(maintenance(12L, VehicleMaintenanceConstants.STATUS_REGISTERED));
        assertTrue(assertThrows(ServiceException.class, () -> service.start(1L, 12L, null, "k"))
                .getMessage().contains("仅已确认的维修保养单可开始维修"));
    }

    @Test
    void finish_requiresInProgressAndChecksActualStartAt() {
        VehicleMaintenance inProgress = maintenance(10L, VehicleMaintenanceConstants.STATUS_IN_PROGRESS);
        inProgress.setActualStartAt(LocalDateTime.of(2026, 1, 2, 10, 0));
        when(txService.selectInCompany(1L, 10L)).thenReturn(inProgress);
        VehicleMaintenanceFinishRequest request = new VehicleMaintenanceFinishRequest();
        request.setActualEndAt(LocalDateTime.of(2026, 1, 2, 12, 0));

        service.finish(1L, 10L, request, "k");

        ArgumentCaptor<VehicleMaintenance> captor = ArgumentCaptor.forClass(VehicleMaintenance.class);
        verify(txService).transition(eq(1L), eq(10L), eq(VehicleMaintenanceConstants.STATUS_IN_PROGRESS),
                captor.capture(), eq(VehicleMaintenanceConstants.ACTION_FINISH), eq(null), eq(operator),
                eq("k"), anyString());
        assertEquals(VehicleMaintenanceConstants.STATUS_WAITING_ACCEPTANCE,
                captor.getValue().getMaintenanceStatus());
        assertEquals(LocalDateTime.of(2026, 1, 2, 12, 0), captor.getValue().getActualEndAt());

        VehicleMaintenanceFinishRequest early = new VehicleMaintenanceFinishRequest();
        early.setActualEndAt(LocalDateTime.of(2026, 1, 2, 9, 0));
        assertTrue(assertThrows(ServiceException.class, () -> service.finish(1L, 10L, early, "k"))
                .getMessage().contains("实际完成时间不能早于实际开始时间"));

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(maintenance(11L, VehicleMaintenanceConstants.STATUS_CONFIRMED));
        assertTrue(assertThrows(ServiceException.class, () -> service.finish(1L, 11L, null, "k"))
                .getMessage().contains("仅维修中的维修保养单可完工"));
    }

    @Test
    void accept_blocksSelfAcceptanceAndCompletes() {
        VehicleMaintenance waiting = maintenance(10L, VehicleMaintenanceConstants.STATUS_WAITING_ACCEPTANCE);
        waiting.setCreatedBy(2L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(waiting);

        assertTrue(assertThrows(ServiceException.class, () -> service.accept(1L, 10L, "k"))
                .getMessage().contains("验收人不能与制单人相同"));
        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any(), any(), any());

        setOperator(3L);
        service.accept(1L, 10L, "k");

        ArgumentCaptor<VehicleMaintenance> captor = ArgumentCaptor.forClass(VehicleMaintenance.class);
        verify(txService).transition(eq(1L), eq(10L),
                eq(VehicleMaintenanceConstants.STATUS_WAITING_ACCEPTANCE), captor.capture(),
                eq(VehicleMaintenanceConstants.ACTION_ACCEPT), eq(null), eq(operator), eq("k"), anyString());
        assertEquals(VehicleMaintenanceConstants.STATUS_COMPLETED, captor.getValue().getMaintenanceStatus());
        assertEquals(3L, captor.getValue().getAcceptedBy());

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(maintenance(11L, VehicleMaintenanceConstants.STATUS_IN_PROGRESS));
        assertTrue(assertThrows(ServiceException.class, () -> service.accept(1L, 11L, "k"))
                .getMessage().contains("仅待验收的维修保养单可验收"));
    }

    @Test
    void cancel_blocksTerminalStatusesAndTruncatesReason() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(maintenance(10L, VehicleMaintenanceConstants.STATUS_COMPLETED));
        assertTrue(assertThrows(ServiceException.class,
                        () -> service.cancel(1L, 10L, new VehicleMaintenanceActionRequest(), "k"))
                .getMessage().contains("当前状态不可取消：COMPLETED"));

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(maintenance(11L, VehicleMaintenanceConstants.STATUS_IN_PROGRESS));
        VehicleMaintenanceActionRequest request = new VehicleMaintenanceActionRequest();
        request.setReason("重复登记");
        service.cancel(1L, 11L, request, "k");

        ArgumentCaptor<VehicleMaintenance> captor = ArgumentCaptor.forClass(VehicleMaintenance.class);
        verify(txService).transition(eq(1L), eq(11L), eq(VehicleMaintenanceConstants.STATUS_IN_PROGRESS),
                captor.capture(), eq(VehicleMaintenanceConstants.ACTION_CANCEL), eq("重复登记"), eq(operator),
                eq("k"), anyString());
        assertEquals(VehicleMaintenanceConstants.STATUS_CANCELLED, captor.getValue().getMaintenanceStatus());
    }

    @Test
    void replayAndCompanyIsolation() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(88L);
        assertEquals("88", service.create(request(), "k"));
        VehicleMaintenanceUpsertRequest update = request();
        update.setId(10L);
        service.update(update, "k");
        service.confirm(1L, 10L, "k");
        service.cancel(1L, 10L, null, "k");
        verify(txService, never()).create(any(), any(), any(), any());
        verify(txService, never()).selectInCompany(any(), any());
        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any(), any(), any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(txService.selectInCompany(2L, 10L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(2L, 10L))
                .getMessage().contains("维修保养单不存在或无权访问"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(null))
                .getMessage().contains("查询条件不能为空"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(new VehicleMaintenanceQuery()))
                .getMessage().contains("缺少公司ID"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(null, "k"))
                .getMessage().contains("请求体不能为空"));
        VehicleMaintenanceUpsertRequest noId = request();
        assertTrue(assertThrows(ServiceException.class, () -> service.update(noId, "k"))
                .getMessage().contains("缺少维修保养单ID"));
    }
}
