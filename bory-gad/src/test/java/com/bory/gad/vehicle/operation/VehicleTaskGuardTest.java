package com.bory.gad.vehicle.operation;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.archive.domain.VehicleDriver;
import com.bory.gad.vehicle.archive.mapper.VehicleDriverMapper;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.operation.constants.VehicleTaskConstants;
import com.bory.gad.vehicle.operation.domain.VehicleTask;
import com.bory.gad.vehicle.operation.dto.VehicleTaskAssignRequest;
import com.bory.gad.vehicle.operation.dto.VehicleTaskQuery;
import com.bory.gad.vehicle.operation.dto.VehicleTaskUpsertRequest;
import com.bory.gad.vehicle.operation.service.impl.VehicleTaskServiceImpl;
import com.bory.gad.vehicle.operation.service.impl.VehicleTaskTxService;
import com.bory.gad.vehicle.operation.vo.VehicleTaskVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 车辆任务编排：编号默认 REGISTERED、requested_by/requested_at 后端固定、仅 REGISTERED 可修改/指派、
 * 指派允许不指派驾驶员、仅 ASSIGNED 可开始、仅 IN_PROGRESS 可完成（回写 confirmed_by/confirmed_at）、
 * 仅 REGISTERED/ASSIGNED 可取消、详情/分页与幂等重放。
 */
class VehicleTaskGuardTest extends VehicleOperationGuardTestBase {

    private VehicleTaskTxService txService;

    private VehicleMapper vehicleMapper;

    private VehicleDriverMapper vehicleDriverMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private VehicleTaskServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(VehicleTaskTxService.class);
        vehicleMapper = mock(VehicleMapper.class);
        vehicleDriverMapper = mock(VehicleDriverMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        service = new VehicleTaskServiceImpl(txService, vehicleMapper, vehicleDriverMapper,
                idempotencyGuard, companyScopeResolver, numberGenerator);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(VehicleTaskConstants.NUMBER_TASK, null)).thenReturn("GAD-VTK-000001");
        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(1L, "NORMAL"));
        when(vehicleDriverMapper.selectById(601L)).thenReturn(driver(1L, "ACTIVE"));
    }

    private Vehicle vehicle(long companyId, String status) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(501L);
        vehicle.setCompanyId(companyId);
        vehicle.setVehicleStatus(status);
        vehicle.setDelFlag("0");
        vehicle.setCurrentMileageKm(new BigDecimal("1000"));
        vehicle.setCurrentWorkHours(new BigDecimal("50"));
        return vehicle;
    }

    private VehicleDriver driver(long companyId, String status) {
        VehicleDriver driver = new VehicleDriver();
        driver.setId(601L);
        driver.setCompanyId(companyId);
        driver.setDriverStatus(status);
        return driver;
    }

    private VehicleTaskUpsertRequest createRequest() {
        VehicleTaskUpsertRequest request = new VehicleTaskUpsertRequest();
        request.setCompanyId(1L);
        request.setSiteId(10L);
        request.setTaskType("logistics");
        request.setTaskName(" 成品发运 ");
        request.setTaskDescription("发往客户仓库");
        request.setVehicleId(501L);
        request.setDriverId(601L);
        request.setPlannedStartAt(LocalDateTime.of(2026, 12, 20, 8, 0, 0));
        request.setPlannedEndAt(LocalDateTime.of(2026, 12, 20, 12, 0, 0));
        request.setStartLocationId(301L);
        request.setEndLocationId(302L);
        request.setRemark("备注");
        return request;
    }

    private VehicleTask task(long id, String status) {
        VehicleTask task = new VehicleTask();
        task.setId(id);
        task.setCompanyId(1L);
        task.setSiteId(10L);
        task.setTaskNo("GAD-VTK-000001");
        task.setTaskType("LOGISTICS");
        task.setTaskName("成品发运");
        task.setVehicleId(501L);
        task.setDriverId(601L);
        task.setRequestedBy(2L);
        task.setRequestedAt(LocalDateTime.of(2026, 12, 19, 9, 0, 0));
        task.setPlannedStartAt(LocalDateTime.of(2026, 12, 20, 8, 0, 0));
        task.setPlannedEndAt(LocalDateTime.of(2026, 12, 20, 12, 0, 0));
        task.setTaskStatus(status);
        return task;
    }

    @Test
    void create_generatesNumberAndDefaultsRegistered() {
        when(txService.create(any(VehicleTask.class), eq(operator), eq("k"), anyString()))
                .thenReturn(30L);

        String result = service.create(createRequest(), "k");

        assertEquals("30", result);
        ArgumentCaptor<VehicleTask> captor = ArgumentCaptor.forClass(VehicleTask.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleTask saved = captor.getValue();
        assertEquals(VehicleTaskConstants.STATUS_REGISTERED, saved.getTaskStatus());
        assertEquals("GAD-VTK-000001", saved.getTaskNo());
        assertEquals("LOGISTICS", saved.getTaskType());
        assertEquals("成品发运", saved.getTaskName());
        assertEquals("发往客户仓库", saved.getTaskDescription());
        assertEquals(501L, saved.getVehicleId());
        assertEquals(601L, saved.getDriverId());
        assertEquals(2L, saved.getRequestedBy());
        assertNotNull(saved.getRequestedAt());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getSiteId());
        assertEquals("备注", saved.getRemark());
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(numberGenerator).next(VehicleTaskConstants.NUMBER_TASK, null);
    }

    @Test
    void create_allowsNullVehicleAndDriver() {
        VehicleTaskUpsertRequest request = createRequest();
        request.setVehicleId(null);
        request.setDriverId(null);
        when(txService.create(any(VehicleTask.class), eq(operator), eq("k"), anyString()))
                .thenReturn(31L);

        String result = service.create(request, "k");

        assertEquals("31", result);
        ArgumentCaptor<VehicleTask> captor = ArgumentCaptor.forClass(VehicleTask.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertNull(captor.getValue().getVehicleId());
        assertNull(captor.getValue().getDriverId());
        verify(vehicleMapper, never()).selectById(any());
        verify(vehicleDriverMapper, never()).selectById(any());
    }

    @Test
    void create_replaysIdempotentResultWithoutGeneratingNumber() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(77L);

        String result = service.create(createRequest(), "k");

        assertEquals("77", result);
        verify(txService, never()).create(any(VehicleTask.class), any(), anyString(), anyString());
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void create_validatesRequiredFieldsAndEnums() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        VehicleTaskUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        ServiceException exCompany = assertThrows(ServiceException.class, () -> service.create(noCompany, "k"));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        VehicleTaskUpsertRequest noSite = createRequest();
        noSite.setSiteId(null);
        ServiceException exSite = assertThrows(ServiceException.class, () -> service.create(noSite, "k"));
        assertTrue(exSite.getMessage().contains("站点ID不能为空"));

        VehicleTaskUpsertRequest noType = createRequest();
        noType.setTaskType(" ");
        ServiceException exType = assertThrows(ServiceException.class, () -> service.create(noType, "k"));
        assertTrue(exType.getMessage().contains("任务类型不能为空"));

        VehicleTaskUpsertRequest badType = createRequest();
        badType.setTaskType("FLIGHT");
        ServiceException exBadType = assertThrows(ServiceException.class, () -> service.create(badType, "k"));
        assertTrue(exBadType.getMessage().contains("任务类型不正确"));

        VehicleTaskUpsertRequest noName = createRequest();
        noName.setTaskName("");
        ServiceException exName = assertThrows(ServiceException.class, () -> service.create(noName, "k"));
        assertTrue(exName.getMessage().contains("任务名称不能为空"));

        VehicleTaskUpsertRequest longName = createRequest();
        longName.setTaskName("a".repeat(129));
        ServiceException exLongName = assertThrows(ServiceException.class, () -> service.create(longName, "k"));
        assertTrue(exLongName.getMessage().contains("任务名称超长，最多 128 字符"));
        verify(txService, never()).create(any(VehicleTask.class), any(), anyString(), anyString());
    }

    @Test
    void create_validatesScheduleWindow() {
        VehicleTaskUpsertRequest badWindow = createRequest();
        LocalDateTime start = LocalDateTime.of(2026, 12, 20, 8, 0, 0);
        badWindow.setPlannedStartAt(start);
        badWindow.setPlannedEndAt(start);
        ServiceException exEqual = assertThrows(ServiceException.class, () -> service.create(badWindow, "k"));
        assertTrue(exEqual.getMessage().contains("计划结束时间必须晚于计划开始时间"));

        VehicleTaskUpsertRequest reversed = createRequest();
        reversed.setPlannedStartAt(start);
        reversed.setPlannedEndAt(start.minusHours(1));
        ServiceException exReversed = assertThrows(ServiceException.class, () -> service.create(reversed, "k"));
        assertTrue(exReversed.getMessage().contains("计划结束时间必须晚于计划开始时间"));
        verify(txService, never()).create(any(VehicleTask.class), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsUnusableVehicle() {
        when(vehicleMapper.selectById(501L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exMissing.getMessage().contains("车辆不存在或已删除"));

        Vehicle deleted = vehicle(1L, "NORMAL");
        deleted.setDelFlag("2");
        when(vehicleMapper.selectById(501L)).thenReturn(deleted);
        ServiceException exDeleted = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exDeleted.getMessage().contains("车辆不存在或已删除"));

        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(2L, "NORMAL"));
        ServiceException exForeign = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exForeign.getMessage().contains("车辆不存在或无权访问"));

        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(1L, "SCRAPPED"));
        ServiceException exScrapped = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exScrapped.getMessage().contains("车辆已报废，不能指派任务"));
    }

    @Test
    void create_rejectsInactiveOrMissingDriver() {
        when(vehicleDriverMapper.selectById(601L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exMissing.getMessage().contains("驾驶员不存在或无权访问"));

        when(vehicleDriverMapper.selectById(601L)).thenReturn(driver(2L, "ACTIVE"));
        ServiceException exForeign = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exForeign.getMessage().contains("驾驶员不存在或无权访问"));

        when(vehicleDriverMapper.selectById(601L)).thenReturn(driver(1L, "SUSPENDED"));
        ServiceException exInactive = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exInactive.getMessage().contains("驾驶员不是在岗状态（ACTIVE），不能指派"));
        verify(txService, never()).create(any(VehicleTask.class), any(), anyString(), anyString());
    }

    @Test
    void update_onlyRegisteredAllowedAndPatchesFields() {
        VehicleTaskUpsertRequest noId = createRequest();
        ServiceException exId = assertThrows(ServiceException.class, () -> service.update(noId, "k"));
        assertTrue(exId.getMessage().contains("缺少车辆任务ID"));

        VehicleTaskUpsertRequest missing = createRequest();
        missing.setId(404L);
        when(txService.selectInCompany(1L, 404L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.update(missing, "k"));
        assertTrue(exMissing.getMessage().contains("车辆任务不存在或无权访问"));

        VehicleTaskUpsertRequest request = createRequest();
        request.setId(30L);
        request.setTaskType("transfer");
        request.setTaskName(" 厂内转运 ");
        when(txService.selectInCompany(1L, 30L))
                .thenReturn(task(30L, VehicleTaskConstants.STATUS_ASSIGNED));
        ServiceException exStatus = assertThrows(ServiceException.class, () -> service.update(request, "k"));
        assertTrue(exStatus.getMessage().contains("仅已登记状态的车辆任务可修改"));

        VehicleTask registered = task(30L, VehicleTaskConstants.STATUS_REGISTERED);
        when(txService.selectInCompany(1L, 30L)).thenReturn(registered);

        service.update(request, "k");

        ArgumentCaptor<VehicleTask> captor = ArgumentCaptor.forClass(VehicleTask.class);
        verify(txService).updateRegistered(eq(1L), eq(registered), captor.capture(), eq(operator), eq("k"),
                anyString());
        VehicleTask patch = captor.getValue();
        assertEquals(30L, patch.getId());
        assertEquals("TRANSFER", patch.getTaskType());
        assertEquals("厂内转运", patch.getTaskName());
        assertEquals(10L, patch.getSiteId());
        assertEquals(501L, patch.getVehicleId());
        assertEquals(601L, patch.getDriverId());
    }

    @Test
    void assign_requiresRequestAndRegisteredTask() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.assign(1L, 30L, null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        VehicleTaskAssignRequest noVehicle = new VehicleTaskAssignRequest();
        ServiceException exVehicle = assertThrows(ServiceException.class,
                () -> service.assign(1L, 30L, noVehicle, "k"));
        assertTrue(exVehicle.getMessage().contains("车辆ID不能为空"));

        VehicleTaskAssignRequest request = new VehicleTaskAssignRequest();
        request.setVehicleId(501L);
        request.setDriverId(601L);
        when(txService.selectInCompany(1L, 30L))
                .thenReturn(task(30L, VehicleTaskConstants.STATUS_ASSIGNED));
        ServiceException exStatus = assertThrows(ServiceException.class,
                () -> service.assign(1L, 30L, request, "k"));
        assertTrue(exStatus.getMessage().contains("仅已登记状态的车辆任务可指派"));
        verify(txService, never()).assign(any(), any(), any(), any(), any(), anyString(), anyString());

        when(txService.selectInCompany(1L, 30L))
                .thenReturn(task(30L, VehicleTaskConstants.STATUS_REGISTERED));

        service.assign(1L, 30L, request, "k");

        verify(txService).assign(eq(1L), eq(30L), eq(501L), eq(601L), eq(operator), eq("k"), anyString());
        verify(vehicleMapper).selectById(501L);
        verify(vehicleDriverMapper).selectById(601L);
    }

    @Test
    void assign_allowsNullDriver() {
        when(txService.selectInCompany(1L, 30L))
                .thenReturn(task(30L, VehicleTaskConstants.STATUS_REGISTERED));
        VehicleTaskAssignRequest request = new VehicleTaskAssignRequest();
        request.setVehicleId(501L);

        service.assign(1L, 30L, request, "k");

        verify(txService).assign(eq(1L), eq(30L), eq(501L), isNull(), eq(operator), eq("k"), anyString());
        verify(vehicleDriverMapper, never()).selectById(any());
    }

    @Test
    void assign_rejectsScrappedVehicleAndInactiveDriver() {
        when(txService.selectInCompany(1L, 30L))
                .thenReturn(task(30L, VehicleTaskConstants.STATUS_REGISTERED));
        VehicleTaskAssignRequest request = new VehicleTaskAssignRequest();
        request.setVehicleId(501L);

        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(1L, "SCRAPPED"));
        ServiceException exScrapped = assertThrows(ServiceException.class,
                () -> service.assign(1L, 30L, request, "k"));
        assertTrue(exScrapped.getMessage().contains("车辆已报废，不能指派任务"));

        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(1L, "NORMAL"));
        request.setDriverId(602L);
        when(vehicleDriverMapper.selectById(602L)).thenReturn(null);
        ServiceException exDriver = assertThrows(ServiceException.class,
                () -> service.assign(1L, 30L, request, "k"));
        assertTrue(exDriver.getMessage().contains("驾驶员不存在或无权访问"));
        verify(txService, never()).assign(any(), any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void start_onlyAssignedAllowedAndTransitionsToInProgress() {
        when(txService.selectInCompany(1L, 30L))
                .thenReturn(task(30L, VehicleTaskConstants.STATUS_REGISTERED));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.start(1L, 30L, "k"));
        assertTrue(ex.getMessage().contains("仅已指派的车辆任务可开始"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());

        when(txService.selectInCompany(1L, 30L))
                .thenReturn(task(30L, VehicleTaskConstants.STATUS_ASSIGNED));

        service.start(1L, 30L, "k");

        ArgumentCaptor<VehicleTask> captor = ArgumentCaptor.forClass(VehicleTask.class);
        verify(txService).transition(eq(1L), eq(30L), eq(VehicleTaskConstants.STATUS_ASSIGNED),
                captor.capture(), eq(VehicleTaskConstants.ACTION_START), isNull(), eq(operator), eq("k"),
                anyString());
        assertEquals(VehicleTaskConstants.STATUS_IN_PROGRESS, captor.getValue().getTaskStatus());
    }

    @Test
    void complete_onlyInProgressAllowedAndRecordsConfirmation() {
        when(txService.selectInCompany(1L, 30L))
                .thenReturn(task(30L, VehicleTaskConstants.STATUS_ASSIGNED));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.complete(1L, 30L, "k"));
        assertTrue(ex.getMessage().contains("仅执行中的车辆任务可完成"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());

        when(txService.selectInCompany(1L, 30L))
                .thenReturn(task(30L, VehicleTaskConstants.STATUS_IN_PROGRESS));

        service.complete(1L, 30L, "k");

        ArgumentCaptor<VehicleTask> captor = ArgumentCaptor.forClass(VehicleTask.class);
        verify(txService).transition(eq(1L), eq(30L), eq(VehicleTaskConstants.STATUS_IN_PROGRESS),
                captor.capture(), eq(VehicleTaskConstants.ACTION_COMPLETE), isNull(), eq(operator), eq("k"),
                anyString());
        VehicleTask patch = captor.getValue();
        assertEquals(VehicleTaskConstants.STATUS_COMPLETED, patch.getTaskStatus());
        assertEquals(2L, patch.getConfirmedBy());
        assertNotNull(patch.getConfirmedAt());
    }

    @Test
    void cancel_allowsRegisteredOrAssignedOnly() {
        when(txService.selectInCompany(1L, 30L))
                .thenReturn(task(30L, VehicleTaskConstants.STATUS_IN_PROGRESS));
        ServiceException exProgress = assertThrows(ServiceException.class, () -> service.cancel(1L, 30L, "k"));
        assertTrue(exProgress.getMessage().contains("当前状态不可取消"));

        when(txService.selectInCompany(1L, 30L))
                .thenReturn(task(30L, VehicleTaskConstants.STATUS_COMPLETED));
        ServiceException exDone = assertThrows(ServiceException.class, () -> service.cancel(1L, 30L, "k"));
        assertTrue(exDone.getMessage().contains("当前状态不可取消"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());

        when(txService.selectInCompany(1L, 30L))
                .thenReturn(task(30L, VehicleTaskConstants.STATUS_REGISTERED));
        service.cancel(1L, 30L, "k");

        ArgumentCaptor<VehicleTask> registeredPatch = ArgumentCaptor.forClass(VehicleTask.class);
        verify(txService).transition(eq(1L), eq(30L), eq(VehicleTaskConstants.STATUS_REGISTERED),
                registeredPatch.capture(), eq(VehicleTaskConstants.ACTION_CANCEL), isNull(), eq(operator),
                eq("k"), anyString());
        assertEquals(VehicleTaskConstants.STATUS_CANCELLED, registeredPatch.getValue().getTaskStatus());

        when(txService.selectInCompany(1L, 30L))
                .thenReturn(task(30L, VehicleTaskConstants.STATUS_ASSIGNED));
        service.cancel(1L, 30L, "k");

        ArgumentCaptor<VehicleTask> assignedPatch = ArgumentCaptor.forClass(VehicleTask.class);
        verify(txService).transition(eq(1L), eq(30L), eq(VehicleTaskConstants.STATUS_ASSIGNED),
                assignedPatch.capture(), eq(VehicleTaskConstants.ACTION_CANCEL), isNull(), eq(operator),
                eq("k"), anyString());
        assertEquals(VehicleTaskConstants.STATUS_CANCELLED, assignedPatch.getValue().getTaskStatus());
    }

    @Test
    void detail_mapsTaskVO() {
        when(txService.selectInCompany(1L, 30L))
                .thenReturn(task(30L, VehicleTaskConstants.STATUS_REGISTERED));

        VehicleTaskVO vo = service.detail(1L, 30L);

        assertEquals("30", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("10", vo.getSiteId());
        assertEquals("GAD-VTK-000001", vo.getTaskNo());
        assertEquals("LOGISTICS", vo.getTaskType());
        assertEquals("成品发运", vo.getTaskName());
        assertEquals("501", vo.getVehicleId());
        assertEquals("601", vo.getDriverId());
        assertEquals("2", vo.getRequestedBy());
        assertEquals("2026-12-19 09:00:00", vo.getRequestedAt());
        assertEquals("2026-12-20 08:00:00", vo.getPlannedStartAt());
        assertEquals("2026-12-20 12:00:00", vo.getPlannedEndAt());
        assertEquals(VehicleTaskConstants.STATUS_REGISTERED, vo.getTaskStatus());
    }

    @Test
    void page_mapsRecordsAndRequiresCompanyId() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(exNull.getMessage().contains("查询条件不能为空"));

        VehicleTaskQuery noCompany = new VehicleTaskQuery();
        ServiceException exCompany = assertThrows(ServiceException.class, () -> service.page(noCompany));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        VehicleTaskQuery query = new VehicleTaskQuery();
        query.setCompanyId(1L);
        query.setKeyword("成品");
        query.setPageSize(500L);
        Page<VehicleTask> page = new Page<>(1, 10);
        page.setTotal(1);
        page.setRecords(Collections.singletonList(
                task(30L, VehicleTaskConstants.STATUS_REGISTERED)));
        when(txService.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);

        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        VehicleTaskVO vo = result.getRecords().get(0);
        assertEquals("30", vo.getId());
        assertEquals("GAD-VTK-000001", vo.getTaskNo());
        assertEquals(VehicleTaskConstants.STATUS_REGISTERED, vo.getTaskStatus());
    }

    @Test
    void actions_replayIdempotentlyWithoutSideEffects() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(30L);
        VehicleTaskAssignRequest request = new VehicleTaskAssignRequest();
        request.setVehicleId(501L);

        service.assign(1L, 30L, request, "k");
        service.start(1L, 30L, "k");
        service.complete(1L, 30L, "k");
        service.cancel(1L, 30L, "k");

        verify(txService, never()).selectInCompany(any(), any());
        verify(txService, never()).assign(any(), any(), any(), any(), any(), anyString(), anyString());
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());
    }
}
