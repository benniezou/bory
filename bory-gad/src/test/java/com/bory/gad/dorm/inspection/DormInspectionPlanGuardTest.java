package com.bory.gad.dorm.inspection;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormFloor;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormFloorMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.inspection.constants.DormInspectionConstants;
import com.bory.gad.dorm.inspection.domain.DormInspectionPlan;
import com.bory.gad.dorm.inspection.dto.DormInspectionPlanQuery;
import com.bory.gad.dorm.inspection.dto.DormInspectionPlanStatusRequest;
import com.bory.gad.dorm.inspection.dto.DormInspectionPlanUpsertRequest;
import com.bory.gad.dorm.inspection.mapper.DormInspectionPlanMapper;
import com.bory.gad.dorm.inspection.service.impl.DormInspectionPlanServiceImpl;
import com.bory.gad.dorm.inspection.service.impl.DormInspectionPlanTxService;
import com.bory.gad.dorm.inspection.vo.DormInspectionPlanVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 宿舍检查计划守卫：手工编号拒绝、字段/日期/范围(ALL/BUILDING/FLOOR/ROOM)与楼栋楼层房间归属校验、
 * 计划状态机(DRAFT→ACTIVE↔SUSPENDED→CLOSED)、CLOSED 终态保护、跨公司隔离与 CAS。
 */
class DormInspectionPlanGuardTest extends DormInspectionGuardTestBase {

    private DormInspectionPlanMapper planMapper;

    private DormBuildingMapper buildingMapper;

    private DormFloorMapper floorMapper;

    private DormRoomMapper roomMapper;

    private IDormBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private BusinessNumberGenerator numberGenerator;

    private CompanyScopeResolver companyScopeResolver;

    private DormInspectionPlanServiceImpl service;

    @BeforeEach
    void setUp() {
        planMapper = mock(DormInspectionPlanMapper.class);
        buildingMapper = mock(DormBuildingMapper.class);
        floorMapper = mock(DormFloorMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        businessHistoryService = mock(IDormBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        DormInspectionPlanTxService realTx = new DormInspectionPlanTxService(planMapper,
                businessHistoryService, auditTrail, idempotencyGuard, numberGenerator);
        service = new DormInspectionPlanServiceImpl(realTx, planMapper, buildingMapper, floorMapper,
                roomMapper, idempotencyGuard, companyScopeResolver);

        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(eq(DormInspectionConstants.NUMBER_PLAN), isNull()))
                .thenReturn("GAD-DIP000001");
        when(planMapper.insert(any(DormInspectionPlan.class))).thenAnswer(invocation -> {
            DormInspectionPlan entity = invocation.getArgument(0);
            entity.setId(4101L);
            return 1;
        });
        when(planMapper.update(isNull(), any())).thenReturn(1);
        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 1L));
        when(floorMapper.selectById(110L)).thenReturn(floor(110L, 10L));
        when(roomMapper.selectById(210L)).thenReturn(room(210L, 1L, 10L, 110L));
    }

    private static DormBuilding building(long id, long companyId) {
        DormBuilding building = new DormBuilding();
        building.setId(id);
        building.setCompanyId(companyId);
        return building;
    }

    private static DormFloor floor(long id, long buildingId) {
        DormFloor floor = new DormFloor();
        floor.setId(id);
        floor.setBuildingId(buildingId);
        return floor;
    }

    private static DormRoom room(long id, long companyId, long buildingId, long floorId) {
        DormRoom room = new DormRoom();
        room.setId(id);
        room.setCompanyId(companyId);
        room.setBuildingId(buildingId);
        room.setFloorId(floorId);
        return room;
    }

    private static DormInspectionPlan plan(long id, long companyId, String status) {
        DormInspectionPlan plan = new DormInspectionPlan();
        plan.setId(id);
        plan.setCompanyId(companyId);
        plan.setPlanNo("GAD-DIP000009");
        plan.setPlanName("月度卫生检查");
        plan.setInspectionScope("ALL");
        plan.setInspectionType("HYGIENE");
        plan.setFrequencyType("MONTHLY");
        plan.setPlannedStartDate(LocalDate.of(2026, 7, 1));
        plan.setPlannedEndDate(LocalDate.of(2026, 7, 31));
        plan.setResponsibleEmployeeId(8L);
        plan.setStatus(status);
        plan.setRemark("备注");
        plan.setCreatedBy(7L);
        plan.setCreatedAt(LocalDateTime.of(2026, 7, 1, 10, 0));
        plan.setUpdatedAt(LocalDateTime.of(2026, 7, 1, 11, 0));
        return plan;
    }

    private static DormInspectionPlanUpsertRequest planRequest() {
        DormInspectionPlanUpsertRequest request = new DormInspectionPlanUpsertRequest();
        request.setCompanyId(1L);
        request.setPlanName(" 月度卫生检查 ");
        request.setInspectionScope("all");
        request.setInspectionType("hygiene");
        request.setFrequencyType("monthly");
        request.setPlannedStartDate(LocalDate.of(2026, 7, 1));
        request.setPlannedEndDate(LocalDate.of(2026, 7, 31));
        request.setResponsibleEmployeeId(8L);
        request.setRemark(" 重点检查 ");
        return request;
    }

    private static DormInspectionPlanStatusRequest statusRequest(String targetStatus) {
        DormInspectionPlanStatusRequest request = new DormInspectionPlanStatusRequest();
        request.setTargetStatus(targetStatus);
        return request;
    }

    @Test
    void create_rejectsManualNumberAndInvalidFields() {
        ServiceException nullEx = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertEquals("请求体不能为空", nullEx.getMessage());

        DormInspectionPlanUpsertRequest manual = planRequest();
        manual.setPlanNo("GAD-DIP999999");
        ServiceException manualEx = assertThrows(ServiceException.class, () -> service.create(manual, "k"));
        assertEquals("检查计划编号由系统生成，不允许手工指定", manualEx.getMessage());

        DormInspectionPlanUpsertRequest noName = planRequest();
        noName.setPlanName("  ");
        ServiceException nameEx = assertThrows(ServiceException.class, () -> service.create(noName, "k"));
        assertEquals("检查计划名称不能为空", nameEx.getMessage());

        DormInspectionPlanUpsertRequest noScope = planRequest();
        noScope.setInspectionScope(null);
        ServiceException scopeEx = assertThrows(ServiceException.class, () -> service.create(noScope, "k"));
        assertEquals("检查范围不能为空", scopeEx.getMessage());

        DormInspectionPlanUpsertRequest badScope = planRequest();
        badScope.setInspectionScope("bad");
        ServiceException badScopeEx = assertThrows(ServiceException.class, () -> service.create(badScope, "k"));
        assertEquals("检查范围不正确：BAD", badScopeEx.getMessage());

        DormInspectionPlanUpsertRequest noType = planRequest();
        noType.setInspectionType(null);
        ServiceException typeEx = assertThrows(ServiceException.class, () -> service.create(noType, "k"));
        assertEquals("检查类型不能为空", typeEx.getMessage());

        DormInspectionPlanUpsertRequest badFrequency = planRequest();
        badFrequency.setFrequencyType("hourly");
        ServiceException frequencyEx = assertThrows(ServiceException.class,
                () -> service.create(badFrequency, "k"));
        assertEquals("检查频次不正确：HOURLY", frequencyEx.getMessage());

        DormInspectionPlanUpsertRequest noStart = planRequest();
        noStart.setPlannedStartDate(null);
        ServiceException startEx = assertThrows(ServiceException.class, () -> service.create(noStart, "k"));
        assertEquals("计划开始日期不能为空", startEx.getMessage());

        DormInspectionPlanUpsertRequest badEnd = planRequest();
        badEnd.setPlannedEndDate(LocalDate.of(2026, 6, 30));
        ServiceException endEx = assertThrows(ServiceException.class, () -> service.create(badEnd, "k"));
        assertEquals("计划结束日期不能早于计划开始日期", endEx.getMessage());

        DormInspectionPlanUpsertRequest badStatus = planRequest();
        badStatus.setStatus("CLOSED");
        ServiceException statusEx = assertThrows(ServiceException.class, () -> service.create(badStatus, "k"));
        assertEquals("检查计划状态不正确：CLOSED", statusEx.getMessage());

        DormInspectionPlanUpsertRequest badBuilding = planRequest();
        badBuilding.setBuildingId(0L);
        ServiceException buildingIdEx = assertThrows(ServiceException.class,
                () -> service.create(badBuilding, "k"));
        assertEquals("楼栋ID格式不正确", buildingIdEx.getMessage());

        verify(planMapper, never()).insert(any(DormInspectionPlan.class));
    }

    @Test
    void create_validatesScopeAndLocationOwnership() {
        DormInspectionPlanUpsertRequest allWithBuilding = planRequest();
        allWithBuilding.setBuildingId(10L);
        ServiceException allEx = assertThrows(ServiceException.class,
                () -> service.create(allWithBuilding, "k"));
        assertEquals("检查范围为全部(ALL)时不能指定楼栋/楼层/房间", allEx.getMessage());

        DormInspectionPlanUpsertRequest buildingMissing = planRequest();
        buildingMissing.setInspectionScope("building");
        ServiceException buildingMissingEx = assertThrows(ServiceException.class,
                () -> service.create(buildingMissing, "k"));
        assertEquals("检查范围为楼栋(BUILDING)时必须指定楼栋", buildingMissingEx.getMessage());

        DormInspectionPlanUpsertRequest buildingWithFloor = planRequest();
        buildingWithFloor.setInspectionScope("BUILDING");
        buildingWithFloor.setBuildingId(10L);
        buildingWithFloor.setFloorId(110L);
        ServiceException buildingFloorEx = assertThrows(ServiceException.class,
                () -> service.create(buildingWithFloor, "k"));
        assertEquals("检查范围为楼栋(BUILDING)时不能指定楼层或房间", buildingFloorEx.getMessage());

        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 2L));
        DormInspectionPlanUpsertRequest buildingCrossCompany = planRequest();
        buildingCrossCompany.setInspectionScope("BUILDING");
        buildingCrossCompany.setBuildingId(10L);
        ServiceException buildingCompanyEx = assertThrows(ServiceException.class,
                () -> service.create(buildingCrossCompany, "k"));
        assertEquals("楼栋不存在或无权访问", buildingCompanyEx.getMessage());
        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 1L));

        DormInspectionPlanUpsertRequest floorMissing = planRequest();
        floorMissing.setInspectionScope("FLOOR");
        floorMissing.setBuildingId(10L);
        ServiceException floorMissingEx = assertThrows(ServiceException.class,
                () -> service.create(floorMissing, "k"));
        assertEquals("检查范围为楼层(FLOOR)时必须指定楼栋和楼层", floorMissingEx.getMessage());

        DormInspectionPlanUpsertRequest floorWithRoom = planRequest();
        floorWithRoom.setInspectionScope("FLOOR");
        floorWithRoom.setBuildingId(10L);
        floorWithRoom.setFloorId(110L);
        floorWithRoom.setRoomId(210L);
        ServiceException floorRoomEx = assertThrows(ServiceException.class,
                () -> service.create(floorWithRoom, "k"));
        assertEquals("检查范围为楼层(FLOOR)时不能指定房间", floorRoomEx.getMessage());

        when(floorMapper.selectById(110L)).thenReturn(floor(110L, 11L));
        DormInspectionPlanUpsertRequest floorWrong = planRequest();
        floorWrong.setInspectionScope("FLOOR");
        floorWrong.setBuildingId(10L);
        floorWrong.setFloorId(110L);
        ServiceException floorWrongEx = assertThrows(ServiceException.class,
                () -> service.create(floorWrong, "k"));
        assertEquals("楼层不存在或不属于所选楼栋", floorWrongEx.getMessage());
        when(floorMapper.selectById(110L)).thenReturn(floor(110L, 10L));

        DormInspectionPlanUpsertRequest roomMissing = planRequest();
        roomMissing.setInspectionScope("ROOM");
        roomMissing.setBuildingId(10L);
        ServiceException roomMissingEx = assertThrows(ServiceException.class,
                () -> service.create(roomMissing, "k"));
        assertEquals("检查范围为房间(ROOM)时必须指定楼栋和房间", roomMissingEx.getMessage());

        when(roomMapper.selectById(210L)).thenReturn(room(210L, 2L, 10L, 110L));
        DormInspectionPlanUpsertRequest roomCrossCompany = planRequest();
        roomCrossCompany.setInspectionScope("ROOM");
        roomCrossCompany.setBuildingId(10L);
        roomCrossCompany.setRoomId(210L);
        ServiceException roomCompanyEx = assertThrows(ServiceException.class,
                () -> service.create(roomCrossCompany, "k"));
        assertEquals("房间不存在或无权访问", roomCompanyEx.getMessage());

        when(roomMapper.selectById(210L)).thenReturn(room(210L, 1L, 11L, 110L));
        DormInspectionPlanUpsertRequest roomWrongBuilding = planRequest();
        roomWrongBuilding.setInspectionScope("ROOM");
        roomWrongBuilding.setBuildingId(10L);
        roomWrongBuilding.setRoomId(210L);
        ServiceException roomBuildingEx = assertThrows(ServiceException.class,
                () -> service.create(roomWrongBuilding, "k"));
        assertEquals("房间不属于所选楼栋", roomBuildingEx.getMessage());

        when(roomMapper.selectById(210L)).thenReturn(room(210L, 1L, 10L, 111L));
        DormInspectionPlanUpsertRequest floorRoomMismatch = planRequest();
        floorRoomMismatch.setInspectionScope("ROOM");
        floorRoomMismatch.setBuildingId(10L);
        floorRoomMismatch.setFloorId(110L);
        floorRoomMismatch.setRoomId(210L);
        ServiceException mismatchEx = assertThrows(ServiceException.class,
                () -> service.create(floorRoomMismatch, "k"));
        assertEquals("楼层与房间归属不一致", mismatchEx.getMessage());
        when(roomMapper.selectById(210L)).thenReturn(room(210L, 1L, 10L, 110L));

        DormInspectionPlanUpsertRequest roomValid = planRequest();
        roomValid.setInspectionScope("room");
        roomValid.setBuildingId(10L);
        roomValid.setFloorId(110L);
        roomValid.setRoomId(210L);
        String id = service.create(roomValid, "k");
        assertEquals("4101", id);
        verify(planMapper, times(1)).insert(any(DormInspectionPlan.class));
        verify(companyScopeResolver, org.mockito.Mockito.atLeastOnce()).assertWritable(2L, 1L);
    }

    @Test
    void create_defaultsActiveAndExplicitDraft_writesHistoryAuditIdempotency() {
        ArgumentCaptor<DormInspectionPlan> entityCaptor = ArgumentCaptor.forClass(DormInspectionPlan.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        String id = service.create(planRequest(), "k");
        assertEquals("4101", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(planMapper).insert(entityCaptor.capture());
        DormInspectionPlan saved = entityCaptor.getValue();
        assertEquals("GAD-DIP000001", saved.getPlanNo());
        assertEquals("月度卫生检查", saved.getPlanName());
        assertEquals("ALL", saved.getInspectionScope());
        assertEquals("HYGIENE", saved.getInspectionType());
        assertEquals("MONTHLY", saved.getFrequencyType());
        assertEquals(LocalDate.of(2026, 7, 1), saved.getPlannedStartDate());
        assertEquals(LocalDate.of(2026, 7, 31), saved.getPlannedEndDate());
        assertEquals(8L, saved.getResponsibleEmployeeId());
        assertEquals("重点检查", saved.getRemark());
        assertEquals("ACTIVE", saved.getStatus());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(2L, saved.getCreatedBy());

        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(4101L),
                eq(DormBaseConstants.BIZ_CHANGE_CREATE), isNull(), afterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_PLAN_CREATE_REASON), eq(2L));
        assertTrue(afterCaptor.getValue().contains("\"planNo\":\"GAD-DIP000001\""));
        assertTrue(afterCaptor.getValue().contains("\"status\":\"ACTIVE\""));
        assertTrue(afterCaptor.getValue().contains("\"plannedStartDate\":\"2026-07-01\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION_PLAN), eq(4101L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("ACTIVE"),
                eq(DormInspectionConstants.ACTION_CREATE), eq(operator),
                eq(DormInspectionConstants.DEFAULT_PLAN_CREATE_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION_PLAN), eq("k"),
                anyString(), eq(4101L), eq(1L), eq(2L));

        clearInvocations(planMapper, businessHistoryService, auditTrail, idempotencyGuard);
        DormInspectionPlanUpsertRequest draft = planRequest();
        draft.setStatus("draft");
        assertEquals("4101", service.create(draft, "k2"));
        ArgumentCaptor<DormInspectionPlan> draftCaptor = ArgumentCaptor.forClass(DormInspectionPlan.class);
        verify(planMapper).insert(draftCaptor.capture());
        assertEquals("DRAFT", draftCaptor.getValue().getStatus());
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION_PLAN), eq(4101L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"),
                eq(DormInspectionConstants.ACTION_CREATE), eq(operator),
                eq(DormInspectionConstants.DEFAULT_PLAN_CREATE_REASON));
    }

    @Test
    void changeStatus_stateMachineGuardsAndHappyPaths() {
        ServiceException targetNull = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 4201L, statusRequest(null), "k"));
        assertEquals("目标状态不能为空", targetNull.getMessage());

        ServiceException targetBad = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 4201L, statusRequest("bad"), "k"));
        assertEquals("目标状态不正确：BAD", targetBad.getMessage());

        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 4201L, statusRequest("ACTIVE"), "k"));
        assertEquals("检查计划不存在或无权访问", missing.getMessage());

        when(planMapper.selectById(4201L)).thenReturn(plan(4201L, 2L, "ACTIVE"));
        ServiceException crossCompany = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 4201L, statusRequest("CLOSED"), "k"));
        assertEquals("检查计划不存在或无权访问", crossCompany.getMessage());

        when(planMapper.selectById(4201L)).thenReturn(plan(4201L, 1L, "ACTIVE"));
        ServiceException sameActive = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 4201L, statusRequest("active"), "k"));
        assertEquals("检查计划已处于该状态，不允许重复变更", sameActive.getMessage());

        when(planMapper.selectById(4201L)).thenReturn(plan(4201L, 1L, "CLOSED"));
        ServiceException sameClosed = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 4201L, statusRequest("CLOSED"), "k"));
        assertEquals("检查计划已处于该状态，不允许重复变更", sameClosed.getMessage());

        ServiceException closedChange = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 4201L, statusRequest("ACTIVE"), "k"));
        assertEquals("已关闭(CLOSED)的检查计划不允许变更状态", closedChange.getMessage());

        when(planMapper.selectById(4201L)).thenReturn(plan(4201L, 1L, "DRAFT"));
        ServiceException invalidTransit = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 4201L, statusRequest("SUSPENDED"), "k"));
        assertEquals("当前状态不允许变更为目标状态", invalidTransit.getMessage());

        DormInspectionPlanStatusRequest mismatchCompany = statusRequest("ACTIVE");
        mismatchCompany.setCompanyId(2L);
        ServiceException mismatch = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 4201L, mismatchCompany, "k"));
        assertEquals("请求体公司ID与路径公司ID不一致", mismatch.getMessage());

        when(planMapper.selectById(4201L)).thenReturn(plan(4201L, 1L, "DRAFT"));
        service.changeStatus(1L, 4201L, statusRequest("active"), "k");
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION_PLAN), eq(4201L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("ACTIVE"),
                eq(DormInspectionConstants.ACTION_STATUS), eq(operator),
                eq(DormInspectionConstants.DEFAULT_PLAN_STATUS_REASON));
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(4201L),
                eq(DormBaseConstants.BIZ_CHANGE_STATUS), anyString(), anyString(), anyString(), eq(2L));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION_PLAN), eq("k"),
                anyString(), eq(4201L), eq(1L), eq(2L));

        when(planMapper.selectById(4201L)).thenReturn(plan(4201L, 1L, "ACTIVE"));
        DormInspectionPlanStatusRequest aliasClosed = statusRequest(null);
        aliasClosed.setStatus("closed");
        service.changeStatus(1L, 4201L, aliasClosed, "k2");
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION_PLAN), eq(4201L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("CLOSED"),
                eq(DormInspectionConstants.ACTION_STATUS), eq(operator),
                eq(DormInspectionConstants.DEFAULT_PLAN_STATUS_REASON));
        verify(planMapper, times(2)).update(isNull(), any());
    }

    @Test
    void update_guardsReplayAndCas() {
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.update(4201L, planRequest(), "k"));
        assertEquals("检查计划不存在或无权访问", missing.getMessage());

        DormInspectionPlanUpsertRequest manual = planRequest();
        manual.setPlanNo("GAD-DIP999999");
        ServiceException manualEx = assertThrows(ServiceException.class,
                () -> service.update(4201L, manual, "k"));
        assertEquals("检查计划编号由系统生成，不允许手工指定", manualEx.getMessage());

        when(planMapper.selectById(4201L)).thenReturn(plan(4201L, 1L, "CLOSED"));
        ServiceException closedEx = assertThrows(ServiceException.class,
                () -> service.update(4201L, planRequest(), "k"));
        assertEquals("已关闭(CLOSED)的检查计划不允许修改", closedEx.getMessage());

        when(planMapper.selectById(4201L)).thenReturn(plan(4201L, 1L, "ACTIVE"));
        DormInspectionPlanUpsertRequest statusChange = planRequest();
        statusChange.setStatus("DRAFT");
        ServiceException statusEx = assertThrows(ServiceException.class,
                () -> service.update(4201L, statusChange, "k"));
        assertEquals("检查计划状态请通过状态变更接口维护", statusEx.getMessage());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(7L);
        clearInvocations(planMapper);
        service.update(4201L, planRequest(), "k2");
        verify(planMapper, never()).selectById(any());
        verify(planMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(planMapper.selectById(4201L)).thenReturn(plan(4201L, 1L, "ACTIVE"));
        DormInspectionPlanUpsertRequest valid = planRequest();
        valid.setPlanName("新计划");
        valid.setInspectionScope("building");
        valid.setBuildingId(10L);
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        service.update(4201L, valid, "k");
        verify(planMapper).update(isNull(), any());
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(4201L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_PLAN_UPDATE_REASON), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"planName\":\"月度卫生检查\""));
        assertTrue(afterCaptor.getValue().contains("\"planName\":\"新计划\""));
        assertTrue(afterCaptor.getValue().contains("\"inspectionScope\":\"BUILDING\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION_PLAN), eq(4201L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("ACTIVE"),
                eq(DormInspectionConstants.ACTION_UPDATE), eq(operator),
                eq(DormInspectionConstants.DEFAULT_PLAN_UPDATE_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION_PLAN), eq("k"),
                anyString(), eq(4201L), eq(1L), eq(2L));

        clearInvocations(planMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(planMapper.update(isNull(), any())).thenReturn(0);
        when(planMapper.selectById(4201L)).thenReturn(plan(4201L, 1L, "ACTIVE"));
        DormInspectionPlanUpsertRequest cas = planRequest();
        cas.setPlanName("CAS 冲突");
        ServiceException casEx = assertThrows(ServiceException.class,
                () -> service.update(4201L, cas, "k2"));
        assertEquals("检查计划已被他人修改或删除，请刷新后重试", casEx.getMessage());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(),
                any(), any(), any());
    }

    @Test
    void detailAndPage_companyIsolationAndVoFormatting() {
        ServiceException noCompany = assertThrows(ServiceException.class, () -> service.detail(null, 4201L));
        assertEquals("缺少公司ID", noCompany.getMessage());
        ServiceException noId = assertThrows(ServiceException.class, () -> service.detail(1L, null));
        assertEquals("检查计划ID不能为空", noId.getMessage());
        ServiceException missing = assertThrows(ServiceException.class, () -> service.detail(1L, 4201L));
        assertEquals("检查计划不存在或无权访问", missing.getMessage());

        when(planMapper.selectById(4201L)).thenReturn(plan(4201L, 2L, "ACTIVE"));
        ServiceException crossCompany = assertThrows(ServiceException.class, () -> service.detail(1L, 4201L));
        assertEquals("检查计划不存在或无权访问", crossCompany.getMessage());

        DormInspectionPlan detailPlan = plan(4201L, 1L, "ACTIVE");
        detailPlan.setBuildingId(10L);
        detailPlan.setFloorId(110L);
        detailPlan.setRoomId(210L);
        when(planMapper.selectById(4201L)).thenReturn(detailPlan);
        DormInspectionPlanVO vo = service.detail(1L, 4201L);
        assertEquals("4201", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-DIP000009", vo.getPlanNo());
        assertEquals("月度卫生检查", vo.getPlanName());
        assertEquals("ALL", vo.getInspectionScope());
        assertEquals("10", vo.getBuildingId());
        assertEquals("110", vo.getFloorId());
        assertEquals("210", vo.getRoomId());
        assertEquals("HYGIENE", vo.getInspectionType());
        assertEquals("MONTHLY", vo.getFrequencyType());
        assertEquals("2026-07-01", vo.getPlannedStartDate());
        assertEquals("2026-07-31", vo.getPlannedEndDate());
        assertEquals("8", vo.getResponsibleEmployeeId());
        assertEquals("ACTIVE", vo.getStatus());
        assertEquals("备注", vo.getRemark());
        assertEquals("7", vo.getCreatedBy());
        assertEquals("2026-07-01 10:00:00", vo.getCreatedAt());
        assertEquals("2026-07-01 11:00:00", vo.getUpdatedAt());

        ServiceException pageNull = assertThrows(ServiceException.class, () -> service.page(null));
        assertEquals("查询条件不能为空", pageNull.getMessage());
        DormInspectionPlanQuery noCompanyQuery = new DormInspectionPlanQuery();
        ServiceException pageNoCompany = assertThrows(ServiceException.class,
                () -> service.page(noCompanyQuery));
        assertEquals("缺少公司ID", pageNoCompany.getMessage());
        DormInspectionPlanQuery badScopeQuery = new DormInspectionPlanQuery();
        badScopeQuery.setCompanyId(1L);
        badScopeQuery.setInspectionScope("bad");
        ServiceException pageBadScope = assertThrows(ServiceException.class,
                () -> service.page(badScopeQuery));
        assertEquals("检查范围不正确：BAD", pageBadScope.getMessage());

        when(planMapper.selectPage(any(), any())).thenReturn(null);
        DormInspectionPlanQuery emptyQuery = new DormInspectionPlanQuery();
        emptyQuery.setCompanyId(1L);
        assertEquals(0, service.page(emptyQuery).getTotal());

        Page<DormInspectionPlan> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(plan(4201L, 1L, "ACTIVE")));
        when(planMapper.selectPage(any(), any())).thenReturn(page);
        DormInspectionPlanQuery query = new DormInspectionPlanQuery();
        query.setCompanyId(1L);
        query.setInspectionScope("all");
        query.setInspectionType("hygiene");
        query.setFrequencyType("monthly");
        query.setStatus("active");
        query.setBuildingId(10L);
        query.setKeyword("卫生");
        var result = service.page(query);
        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        assertEquals("4201", result.getRecords().get(0).getId());
        verify(planMapper, times(2)).selectPage(any(), any());
    }
}
