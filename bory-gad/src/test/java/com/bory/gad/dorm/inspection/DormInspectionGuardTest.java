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
import com.bory.gad.dorm.inspection.domain.DormInspection;
import com.bory.gad.dorm.inspection.domain.DormInspectionItem;
import com.bory.gad.dorm.inspection.domain.DormInspectionPlan;
import com.bory.gad.dorm.inspection.domain.DormInspectionResult;
import com.bory.gad.dorm.inspection.domain.DormRectification;
import com.bory.gad.dorm.inspection.dto.DormInspectionActionRequest;
import com.bory.gad.dorm.inspection.dto.DormInspectionQuery;
import com.bory.gad.dorm.inspection.dto.DormInspectionUpsertRequest;
import com.bory.gad.dorm.inspection.mapper.DormInspectionItemMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionPlanMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionResultMapper;
import com.bory.gad.dorm.inspection.mapper.DormRectificationMapper;
import com.bory.gad.dorm.inspection.service.impl.DormInspectionServiceImpl;
import com.bory.gad.dorm.inspection.service.impl.DormInspectionTxService;
import com.bory.gad.dorm.inspection.service.impl.DormRectificationTxService;
import com.bory.gad.dorm.inspection.vo.DormInspectionVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
 * 宿舍检查记录守卫：新建(编号/位置归属/计划类型继承与一致)、草稿编辑、完成检查聚合(PASSED/FAILED/RECTIFICATION)、
 * 必检项目覆盖、同事务自动生成整改任务、复核人分离、取消终态、跨公司与 CAS/幂等重放。
 */
class DormInspectionGuardTest extends DormInspectionGuardTestBase {

    private DormInspectionMapper inspectionMapper;

    private DormInspectionPlanMapper planMapper;

    private DormInspectionItemMapper itemMapper;

    private DormInspectionResultMapper resultMapper;

    private DormBuildingMapper buildingMapper;

    private DormFloorMapper floorMapper;

    private DormRoomMapper roomMapper;

    private DormRectificationMapper rectificationMapper;

    private IDormBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private BusinessNumberGenerator numberGenerator;

    private CompanyScopeResolver companyScopeResolver;

    private DormInspectionTxService realTx;

    private DormInspectionServiceImpl service;

    @BeforeEach
    void setUp() {
        inspectionMapper = mock(DormInspectionMapper.class);
        planMapper = mock(DormInspectionPlanMapper.class);
        itemMapper = mock(DormInspectionItemMapper.class);
        resultMapper = mock(DormInspectionResultMapper.class);
        buildingMapper = mock(DormBuildingMapper.class);
        floorMapper = mock(DormFloorMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        rectificationMapper = mock(DormRectificationMapper.class);
        businessHistoryService = mock(IDormBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        DormRectificationTxService realRectTx = new DormRectificationTxService(rectificationMapper,
                businessHistoryService, auditTrail, idempotencyGuard, numberGenerator);
        realTx = new DormInspectionTxService(inspectionMapper, realRectTx, businessHistoryService,
                auditTrail, idempotencyGuard, numberGenerator);
        service = new DormInspectionServiceImpl(realTx, inspectionMapper, planMapper, itemMapper,
                resultMapper, buildingMapper, floorMapper, roomMapper, idempotencyGuard,
                companyScopeResolver);

        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.requireKey("k3")).thenReturn("k3");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(eq(DormInspectionConstants.NUMBER_INSPECTION), isNull()))
                .thenReturn("GAD-DI000001");
        when(numberGenerator.next(eq(DormInspectionConstants.NUMBER_RECTIFICATION), isNull()))
                .thenReturn("GAD-DR000001");
        when(inspectionMapper.insert(any(DormInspection.class))).thenAnswer(invocation -> {
            DormInspection entity = invocation.getArgument(0);
            entity.setId(8101L);
            return 1;
        });
        when(inspectionMapper.update(isNull(), any())).thenReturn(1);
        when(rectificationMapper.insert(any(DormRectification.class))).thenAnswer(invocation -> {
            DormRectification entity = invocation.getArgument(0);
            entity.setId(9101L);
            return 1;
        });
        when(resultMapper.selectList(any())).thenAnswer(invocation -> new ArrayList<>());
        when(itemMapper.selectList(any())).thenAnswer(invocation -> new ArrayList<>());
        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 1L));
        when(floorMapper.selectById(110L)).thenReturn(floor(110L, 10L));
        when(roomMapper.selectById(210L)).thenReturn(room(210L, 1L, 10L, 110L));
        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L, "ACTIVE", "HYGIENE"));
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

    private static DormInspectionPlan plan(long id, long companyId, String status, String inspectionType) {
        DormInspectionPlan plan = new DormInspectionPlan();
        plan.setId(id);
        plan.setCompanyId(companyId);
        plan.setPlanNo("GAD-DIP000009");
        plan.setPlanName("月度卫生检查");
        plan.setInspectionType(inspectionType);
        plan.setStatus(status);
        return plan;
    }

    private static DormInspectionItem item(long id, long planId, String name, int requiredFlag) {
        DormInspectionItem item = new DormInspectionItem();
        item.setId(id);
        item.setPlanId(planId);
        item.setItemName(name);
        item.setItemCode("IT-" + id);
        item.setItemCategory("HYGIENE");
        item.setRequiredFlag(requiredFlag);
        item.setStatus("ACTIVE");
        return item;
    }

    private static DormInspection inspection(long id, long companyId, String status) {
        DormInspection inspection = new DormInspection();
        inspection.setId(id);
        inspection.setCompanyId(companyId);
        inspection.setInspectionNo("GAD-DI000009");
        inspection.setPlanId(7101L);
        inspection.setBuildingId(10L);
        inspection.setFloorId(110L);
        inspection.setRoomId(210L);
        inspection.setInspectionType("HYGIENE");
        inspection.setInspectionAt(LocalDateTime.of(2026, 7, 2, 9, 30));
        inspection.setInspectorEmployeeId(7L);
        inspection.setInspectedEmployeeId(9L);
        inspection.setOverallRemark("总体良好");
        inspection.setStatus(status);
        return inspection;
    }

    private static DormInspectionResult result(long id, long inspectionId, long itemId, String name,
                                               String value, BigDecimal score, String finding,
                                               int rectRequired) {
        DormInspectionResult result = new DormInspectionResult();
        result.setId(id);
        result.setInspectionId(inspectionId);
        result.setInspectionItemId(itemId);
        result.setItemNameSnapshot(name);
        result.setResultValue(value);
        result.setScore(score);
        result.setFindingDescription(finding);
        result.setRectificationRequired(rectRequired);
        return result;
    }

    private static DormInspectionUpsertRequest inspectionRequest() {
        DormInspectionUpsertRequest request = new DormInspectionUpsertRequest();
        request.setCompanyId(1L);
        request.setPlanId(7101L);
        request.setBuildingId(10L);
        request.setFloorId(110L);
        request.setRoomId(210L);
        request.setInspectionType("hygiene");
        request.setInspectionAt(LocalDateTime.of(2026, 7, 2, 9, 30));
        request.setInspectorEmployeeId(7L);
        request.setInspectedEmployeeId(9L);
        request.setOverallRemark(" 总体良好 ");
        return request;
    }

    private static DormInspectionActionRequest actionRequest() {
        return new DormInspectionActionRequest();
    }

    private static DormInspectionActionRequest actionRequest(long companyId) {
        DormInspectionActionRequest request = new DormInspectionActionRequest();
        request.setCompanyId(companyId);
        return request;
    }

    @Test
    void create_validatesManualNumberFieldsLocationAndPlan() {
        ServiceException nullEx = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertEquals("请求体不能为空", nullEx.getMessage());

        DormInspectionUpsertRequest manual = inspectionRequest();
        manual.setInspectionNo("GAD-DI999999");
        ServiceException manualEx = assertThrows(ServiceException.class, () -> service.create(manual, "k"));
        assertEquals("检查记录编号由系统生成，不允许手工指定", manualEx.getMessage());

        DormInspectionUpsertRequest noBuilding = inspectionRequest();
        noBuilding.setBuildingId(null);
        ServiceException buildingEx = assertThrows(ServiceException.class,
                () -> service.create(noBuilding, "k"));
        assertEquals("楼栋ID不能为空", buildingEx.getMessage());

        DormInspectionUpsertRequest badType = inspectionRequest();
        badType.setInspectionType("bad");
        ServiceException badTypeEx = assertThrows(ServiceException.class, () -> service.create(badType, "k"));
        assertEquals("检查类型不正确：BAD", badTypeEx.getMessage());

        DormInspectionUpsertRequest noAt = inspectionRequest();
        noAt.setInspectionAt(null);
        ServiceException atEx = assertThrows(ServiceException.class, () -> service.create(noAt, "k"));
        assertEquals("检查时间不能为空", atEx.getMessage());

        DormInspectionUpsertRequest noInspector = inspectionRequest();
        noInspector.setInspectorEmployeeId(null);
        ServiceException inspectorEx = assertThrows(ServiceException.class,
                () -> service.create(noInspector, "k"));
        assertEquals("检查人不能为空", inspectorEx.getMessage());

        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 2L));
        ServiceException buildingCompanyEx = assertThrows(ServiceException.class,
                () -> service.create(inspectionRequest(), "k"));
        assertEquals("楼栋不存在或无权访问", buildingCompanyEx.getMessage());
        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 1L));

        when(floorMapper.selectById(110L)).thenReturn(floor(110L, 11L));
        ServiceException floorEx = assertThrows(ServiceException.class,
                () -> service.create(inspectionRequest(), "k"));
        assertEquals("楼层不存在或不属于所选楼栋", floorEx.getMessage());
        when(floorMapper.selectById(110L)).thenReturn(floor(110L, 10L));

        when(roomMapper.selectById(210L)).thenReturn(room(210L, 2L, 10L, 110L));
        ServiceException roomCompanyEx = assertThrows(ServiceException.class,
                () -> service.create(inspectionRequest(), "k"));
        assertEquals("房间不存在或无权访问", roomCompanyEx.getMessage());

        when(roomMapper.selectById(210L)).thenReturn(room(210L, 1L, 11L, 110L));
        ServiceException roomBuildingEx = assertThrows(ServiceException.class,
                () -> service.create(inspectionRequest(), "k"));
        assertEquals("房间不属于所选楼栋", roomBuildingEx.getMessage());

        when(roomMapper.selectById(210L)).thenReturn(room(210L, 1L, 10L, 111L));
        ServiceException floorRoomEx = assertThrows(ServiceException.class,
                () -> service.create(inspectionRequest(), "k"));
        assertEquals("楼层与房间归属不一致", floorRoomEx.getMessage());
        when(roomMapper.selectById(210L)).thenReturn(room(210L, 1L, 10L, 110L));

        when(planMapper.selectById(7101L)).thenReturn(null);
        ServiceException planMissingEx = assertThrows(ServiceException.class,
                () -> service.create(inspectionRequest(), "k"));
        assertEquals("检查计划不存在或无权访问", planMissingEx.getMessage());

        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 2L, "ACTIVE", "HYGIENE"));
        ServiceException planCompanyEx = assertThrows(ServiceException.class,
                () -> service.create(inspectionRequest(), "k"));
        assertEquals("检查计划不存在或无权访问", planCompanyEx.getMessage());

        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L, "CLOSED", "HYGIENE"));
        ServiceException planClosedEx = assertThrows(ServiceException.class,
                () -> service.create(inspectionRequest(), "k"));
        assertEquals("已关闭(CLOSED)的检查计划不允许执行检查", planClosedEx.getMessage());

        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L, "ACTIVE", "HYGIENE"));
        DormInspectionUpsertRequest typeMismatch = inspectionRequest();
        typeMismatch.setInspectionType("safety");
        ServiceException mismatchEx = assertThrows(ServiceException.class,
                () -> service.create(typeMismatch, "k"));
        assertEquals("检查类型与检查计划不一致", mismatchEx.getMessage());

        DormInspectionUpsertRequest noPlanNoType = inspectionRequest();
        noPlanNoType.setPlanId(null);
        noPlanNoType.setInspectionType(null);
        ServiceException noTypeEx = assertThrows(ServiceException.class,
                () -> service.create(noPlanNoType, "k"));
        assertEquals("检查类型不能为空", noTypeEx.getMessage());

        verify(inspectionMapper, never()).insert(any(DormInspection.class));
    }

    @Test
    void create_inheritsPlanTypeAndWritesHistoryAuditIdempotency() {
        DormInspectionUpsertRequest request = inspectionRequest();
        request.setInspectionType(null);
        String id = service.create(request, "k");
        assertEquals("8101", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);

        ArgumentCaptor<DormInspection> entityCaptor = ArgumentCaptor.forClass(DormInspection.class);
        verify(inspectionMapper).insert(entityCaptor.capture());
        DormInspection saved = entityCaptor.getValue();
        assertEquals("GAD-DI000001", saved.getInspectionNo());
        assertEquals("DRAFT", saved.getStatus());
        assertEquals("PENDING", saved.getInspectionResult());
        assertNull(saved.getTotalScore());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(7101L, saved.getPlanId());
        assertEquals(10L, saved.getBuildingId());
        assertEquals(110L, saved.getFloorId());
        assertEquals(210L, saved.getRoomId());
        assertEquals("HYGIENE", saved.getInspectionType());
        assertEquals(LocalDateTime.of(2026, 7, 2, 9, 30), saved.getInspectionAt());
        assertEquals(7L, saved.getInspectorEmployeeId());
        assertEquals(9L, saved.getInspectedEmployeeId());
        assertEquals("总体良好", saved.getOverallRemark());
        assertTrue(saved.getCreatedAt() != null && saved.getUpdatedAt() != null);

        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(8101L),
                eq(DormBaseConstants.BIZ_CHANGE_CREATE), isNull(), afterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_INSPECTION_CREATE_REASON), eq(2L));
        assertTrue(afterCaptor.getValue().contains("\"inspectionNo\":\"GAD-DI000001\""));
        assertTrue(afterCaptor.getValue().contains("\"status\":\"DRAFT\""));
        assertTrue(afterCaptor.getValue().contains("\"inspectionResult\":\"PENDING\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION), eq(8101L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"),
                eq(DormInspectionConstants.ACTION_CREATE), eq(operator),
                eq(DormInspectionConstants.DEFAULT_INSPECTION_CREATE_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION), eq("k"),
                anyString(), eq(8101L), eq(1L), eq(2L));

        clearInvocations(inspectionMapper, businessHistoryService, auditTrail, idempotencyGuard);
        DormInspectionUpsertRequest standalone = inspectionRequest();
        standalone.setPlanId(null);
        standalone.setInspectionType("safety");
        assertEquals("8101", service.create(standalone, "k2"));
        ArgumentCaptor<DormInspection> standaloneCaptor = ArgumentCaptor.forClass(DormInspection.class);
        verify(inspectionMapper).insert(standaloneCaptor.capture());
        assertNull(standaloneCaptor.getValue().getPlanId());
        assertEquals("SAFETY", standaloneCaptor.getValue().getInspectionType());
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION), eq("k2"),
                anyString(), eq(8101L), eq(1L), eq(2L));
    }

    @Test
    void update_guardsReplayCasAndHappyPath() {
        ServiceException nullEx = assertThrows(ServiceException.class, () -> service.update(8101L, null, "k"));
        assertEquals("请求体不能为空", nullEx.getMessage());

        DormInspectionUpsertRequest manual = inspectionRequest();
        manual.setInspectionNo("GAD-DI999999");
        ServiceException manualEx = assertThrows(ServiceException.class,
                () -> service.update(8101L, manual, "k"));
        assertEquals("检查记录编号由系统生成，不允许手工指定", manualEx.getMessage());

        ServiceException missingEx = assertThrows(ServiceException.class,
                () -> service.update(8101L, inspectionRequest(), "k"));
        assertEquals("检查记录不存在或无权访问", missingEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, "COMPLETED"));
        ServiceException draftEx = assertThrows(ServiceException.class,
                () -> service.update(8101L, inspectionRequest(), "k"));
        assertEquals("仅草稿(DRAFT)状态的检查记录可修改", draftEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, "DRAFT"));
        when(resultMapper.selectCount(any())).thenReturn(1L);
        DormInspectionUpsertRequest changedPlan = inspectionRequest();
        changedPlan.setPlanId(7102L);
        ServiceException planChangeEx = assertThrows(ServiceException.class,
                () -> service.update(8101L, changedPlan, "k"));
        assertEquals("已录入检查结果明细时不允许变更检查计划", planChangeEx.getMessage());
        when(resultMapper.selectCount(any())).thenReturn(0L);

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(7L);
        clearInvocations(inspectionMapper);
        service.update(8101L, inspectionRequest(), "k2");
        verify(inspectionMapper, never()).selectById(any());
        verify(inspectionMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, "DRAFT"));
        DormInspectionUpsertRequest valid = inspectionRequest();
        valid.setOverallRemark(" 更新备注 ");
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        service.update(8101L, valid, "k");
        verify(inspectionMapper).update(isNull(), any());
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(8101L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_INSPECTION_UPDATE_REASON), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"overallRemark\":\"总体良好\""));
        assertTrue(afterCaptor.getValue().contains("\"overallRemark\":\"更新备注\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION), eq(8101L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"),
                eq(DormInspectionConstants.ACTION_UPDATE), eq(operator),
                eq(DormInspectionConstants.DEFAULT_INSPECTION_UPDATE_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION), eq("k"),
                anyString(), eq(8101L), eq(1L), eq(2L));

        clearInvocations(inspectionMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(inspectionMapper.update(isNull(), any())).thenReturn(0);
        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, "DRAFT"));
        ServiceException casEx = assertThrows(ServiceException.class,
                () -> service.update(8101L, inspectionRequest(), "k2"));
        assertEquals("检查记录已被他人修改或删除，请刷新后重试", casEx.getMessage());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(),
                any(), any(), any());
    }

    @Test
    void complete_guardsAndCasPreventsAutoRectification() {
        ServiceException nullEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 8101L, null, "k"));
        assertEquals("请求体不能为空", nullEx.getMessage());

        ServiceException missingEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 8101L, actionRequest(), "k"));
        assertEquals("检查记录不存在或无权访问", missingEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, "COMPLETED"));
        ServiceException draftEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 8101L, actionRequest(), "k"));
        assertEquals("仅草稿(DRAFT)状态的检查记录可完成检查", draftEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, "DRAFT"));
        when(resultMapper.selectList(any())).thenAnswer(invocation -> new ArrayList<>());
        ServiceException emptyEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 8101L, actionRequest(), "k"));
        assertEquals("至少需要一条检查结果明细才能完成检查", emptyEx.getMessage());

        when(resultMapper.selectList(any())).thenReturn(List.of(
                result(6101L, 8101L, 7201L, "地面卫生", "FAIL", null, null, 0)));
        ServiceException failEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 8101L, actionRequest(), "k"));
        assertEquals("检查结果不合格或需整改时必须填写问题描述", failEx.getMessage());

        when(resultMapper.selectList(any())).thenReturn(List.of(
                result(6101L, 8101L, 7201L, "地面卫生", "PASS", null, null, 1)));
        ServiceException rectEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 8101L, actionRequest(), "k"));
        assertEquals("检查结果不合格或需整改时必须填写问题描述", rectEx.getMessage());

        DormInspectionResult passResult = result(6101L, 8101L, 7201L, "地面卫生", "PASS",
                new BigDecimal("8.50"), null, 0);
        when(resultMapper.selectList(any())).thenReturn(List.of(passResult));
        when(planMapper.selectById(7101L)).thenReturn(null);
        ServiceException planEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 8101L, actionRequest(), "k"));
        assertEquals("检查计划不存在或无权访问", planEx.getMessage());

        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L, "ACTIVE", "HYGIENE"));
        when(itemMapper.selectList(any())).thenReturn(List.of(item(7203L, 7101L, "消防通道", 1)));
        ServiceException requiredEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 8101L, actionRequest(), "k"));
        assertEquals("缺少必检项目检查结果：消防通道", requiredEx.getMessage());
        when(itemMapper.selectList(any())).thenAnswer(invocation -> new ArrayList<>());

        DormInspectionResult rectResult = result(6102L, 8101L, 7201L, "地面卫生", "FAIL",
                null, "地面有积水", 1);
        when(resultMapper.selectList(any())).thenReturn(List.of(rectResult));
        when(inspectionMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(rectificationMapper, idempotencyGuard);
        ServiceException casEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 8101L, actionRequest(), "k"));
        assertEquals("检查记录已被他人修改或删除，请刷新后重试", casEx.getMessage());
        verify(rectificationMapper, never()).insert(any(DormRectification.class));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(),
                any(), any(), any());
        when(inspectionMapper.update(isNull(), any())).thenReturn(1);
    }

    @Test
    void complete_aggregatesResultsAndAutoCreatesRectificationInSameTransaction() {
        // 场景 A：全部合格且无需整改 → PASSED，总分求和 18.00，不生成整改任务
        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, "DRAFT"));
        when(resultMapper.selectList(any())).thenReturn(List.of(
                result(6101L, 8101L, 7201L, "地面卫生", "PASS", new BigDecimal("8.50"), null, 0),
                result(6102L, 8101L, 7202L, "安全通道", "PASS", new BigDecimal("9.50"), null, 0)));
        when(itemMapper.selectList(any())).thenReturn(List.of(item(7201L, 7101L, "地面卫生", 1)));
        service.complete(1L, 8101L, actionRequest(), "k");
        ArgumentCaptor<String> passedAfterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(8101L),
                eq(DormBaseConstants.BIZ_CHANGE_COMPLETE), anyString(), passedAfterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_INSPECTION_COMPLETE_REASON), eq(2L));
        assertTrue(passedAfterCaptor.getValue().contains("\"status\":\"COMPLETED\""));
        assertTrue(passedAfterCaptor.getValue().contains("\"inspectionResult\":\"PASSED\""));
        assertTrue(passedAfterCaptor.getValue().contains("\"totalScore\":\"18.00\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION), eq(8101L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("COMPLETED"),
                eq(DormInspectionConstants.ACTION_COMPLETE), eq(operator),
                eq(DormInspectionConstants.DEFAULT_INSPECTION_COMPLETE_REASON));
        verify(rectificationMapper, never()).insert(any(DormRectification.class));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION), eq("k"),
                anyString(), eq(8101L), eq(1L), eq(2L));

        // 场景 B：存在不合格但无需整改 → FAILED，无得分为 null
        clearInvocations(inspectionMapper, businessHistoryService, auditTrail, idempotencyGuard,
                rectificationMapper);
        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, "DRAFT"));
        when(resultMapper.selectList(any())).thenReturn(List.of(
                result(6103L, 8101L, 7201L, "地面卫生", "FAIL", null, "有垃圾", 0)));
        when(itemMapper.selectList(any())).thenAnswer(invocation -> new ArrayList<>());
        service.complete(1L, 8101L, actionRequest(), "k2");
        ArgumentCaptor<String> failedAfterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(8101L),
                eq(DormBaseConstants.BIZ_CHANGE_COMPLETE), anyString(), failedAfterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_INSPECTION_COMPLETE_REASON), eq(2L));
        assertTrue(failedAfterCaptor.getValue().contains("\"inspectionResult\":\"FAILED\""));
        assertTrue(failedAfterCaptor.getValue().contains("\"totalScore\":null"));
        verify(rectificationMapper, never()).insert(any(DormRectification.class));

        // 场景 C：需整改 → 结论 RECTIFICATION，并在同一事务自动生成 OPEN 整改任务
        clearInvocations(inspectionMapper, rectificationMapper, businessHistoryService, auditTrail,
                idempotencyGuard, numberGenerator);
        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, "DRAFT"));
        when(resultMapper.selectList(any())).thenReturn(List.of(
                result(6101L, 8101L, 7201L, "地面卫生", "FAIL", new BigDecimal("5.00"),
                        "地面有积水", 1)));
        when(itemMapper.selectList(any())).thenAnswer(invocation -> new ArrayList<>());
        when(numberGenerator.next(eq(DormInspectionConstants.NUMBER_RECTIFICATION), isNull()))
                .thenReturn("GAD-DR000001");
        when(rectificationMapper.insert(any(DormRectification.class))).thenAnswer(invocation -> {
            DormRectification entity = invocation.getArgument(0);
            entity.setId(9101L);
            return 1;
        });

        service.complete(1L, 8101L, actionRequest(), "k3");

        ArgumentCaptor<String> inspectionAfterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(8101L),
                eq(DormBaseConstants.BIZ_CHANGE_COMPLETE), anyString(), inspectionAfterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_INSPECTION_COMPLETE_REASON), eq(2L));
        assertTrue(inspectionAfterCaptor.getValue().contains("\"inspectionResult\":\"RECTIFICATION\""));
        assertTrue(inspectionAfterCaptor.getValue().contains("\"status\":\"COMPLETED\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION), eq(8101L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("COMPLETED"),
                eq(DormInspectionConstants.ACTION_COMPLETE), eq(operator),
                eq(DormInspectionConstants.DEFAULT_INSPECTION_COMPLETE_REASON));

        ArgumentCaptor<DormRectification> rectCaptor = ArgumentCaptor.forClass(DormRectification.class);
        verify(rectificationMapper).insert(rectCaptor.capture());
        DormRectification rect = rectCaptor.getValue();
        assertEquals("GAD-DR000001", rect.getRectificationNo());
        assertEquals("OPEN", rect.getStatus());
        assertEquals(1L, rect.getCompanyId());
        assertEquals(8101L, rect.getInspectionId());
        assertEquals(6101L, rect.getInspectionResultId());
        assertEquals(10L, rect.getBuildingId());
        assertEquals(210L, rect.getRoomId());
        assertEquals("地面有积水", rect.getIssueDescription());
        assertEquals(DormInspectionConstants.AUTO_RECTIFICATION_CORRECTIVE_ACTION, rect.getCorrectiveAction());

        ArgumentCaptor<String> rectAfterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(9101L),
                eq(DormBaseConstants.BIZ_CHANGE_CREATE), isNull(), rectAfterCaptor.capture(),
                eq(DormInspectionConstants.AUTO_RECTIFICATION_REASON), eq(2L));
        String rectSnapshot = rectAfterCaptor.getValue();
        assertTrue(rectSnapshot.contains("\"rectificationNo\":\"GAD-DR000001\""));
        assertTrue(rectSnapshot.contains("\"status\":\"OPEN\""));
        assertTrue(rectSnapshot.contains("\"inspectionResultId\":6101"));
        assertTrue(rectSnapshot.contains("\"issueDescription\":\"地面有积水\""));
        assertTrue(rectSnapshot.contains("\"correctiveAction\":\"请按期完成整改\""));
        assertTrue(rectSnapshot.contains("\"buildingId\":10"));
        assertTrue(rectSnapshot.contains("\"roomId\":210"));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_RECTIFICATION), eq(9101L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("OPEN"),
                eq(DormInspectionConstants.ACTION_CREATE), eq(operator),
                eq(DormInspectionConstants.AUTO_RECTIFICATION_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION), eq("k3"),
                anyString(), eq(8101L), eq(1L), eq(2L));
        verify(idempotencyGuard, never()).record(eq(DormInspectionConstants.BIZ_RECTIFICATION),
                anyString(), anyString(), any(), any(), any());
    }

    @Test
    void complete_multipleRectificationResultsInsertAllRectifications() {
        AtomicInteger rectIds = new AtomicInteger(9101);
        when(rectificationMapper.insert(any(DormRectification.class))).thenAnswer(invocation -> {
            DormRectification entity = invocation.getArgument(0);
            entity.setId((long) rectIds.getAndIncrement());
            return 1;
        });
        when(numberGenerator.next(eq(DormInspectionConstants.NUMBER_RECTIFICATION), isNull()))
                .thenReturn("GAD-DR000001", "GAD-DR000002");

        DormInspection current = inspection(8101L, 1L, "DRAFT");
        DormInspection patch = inspection(8101L, 1L, "COMPLETED");
        patch.setInspectionResult("RECTIFICATION");
        List<DormInspectionResult> results = List.of(
                result(6101L, 8101L, 7201L, "地面卫生", "FAIL", null, "地面有积水", 1),
                result(6102L, 8101L, 7202L, "安全通道", "PASS", null, "通道堆放杂物", 1));
        realTx.complete(current, patch, results, "完成检查", operator, "k", "fp");

        verify(rectificationMapper, times(2)).insert(any(DormRectification.class));
        verify(numberGenerator, times(2)).next(eq(DormInspectionConstants.NUMBER_RECTIFICATION), isNull());
        verify(businessHistoryService, times(2)).record(eq(1L),
                eq(DormBaseConstants.BUSINESS_INSPECTION), any(Long.class),
                eq(DormBaseConstants.BIZ_CHANGE_CREATE), isNull(), anyString(),
                eq(DormInspectionConstants.AUTO_RECTIFICATION_REASON), eq(2L));
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(9101L),
                eq(DormBaseConstants.BIZ_CHANGE_CREATE), isNull(), anyString(),
                eq(DormInspectionConstants.AUTO_RECTIFICATION_REASON), eq(2L));
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(9102L),
                eq(DormBaseConstants.BIZ_CHANGE_CREATE), isNull(), anyString(),
                eq(DormInspectionConstants.AUTO_RECTIFICATION_REASON), eq(2L));
        verify(idempotencyGuard, times(1)).record(eq(DormInspectionConstants.BIZ_INSPECTION), eq("k"),
                eq("fp"), eq(8101L), eq(1L), eq(2L));
        verify(idempotencyGuard, never()).record(eq(DormInspectionConstants.BIZ_RECTIFICATION),
                anyString(), anyString(), any(), any(), any());
    }

    @Test
    void verify_guardsSeparationCasAndHappyPath() {
        ServiceException nullEx = assertThrows(ServiceException.class,
                () -> service.verify(1L, 8101L, null, "k"));
        assertEquals("请求体不能为空", nullEx.getMessage());

        ServiceException missingEx = assertThrows(ServiceException.class,
                () -> service.verify(1L, 8101L, actionRequest(), "k"));
        assertEquals("检查记录不存在或无权访问", missingEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, "VERIFIED"));
        ServiceException repeatedEx = assertThrows(ServiceException.class,
                () -> service.verify(1L, 8101L, actionRequest(), "k"));
        assertEquals("检查记录已复核，不允许重复复核", repeatedEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, "DRAFT"));
        ServiceException transitEx = assertThrows(ServiceException.class,
                () -> service.verify(1L, 8101L, actionRequest(), "k"));
        assertEquals("当前状态不允许复核检查记录", transitEx.getMessage());

        DormInspection selfInspected = inspection(8101L, 1L, "COMPLETED");
        selfInspected.setInspectorEmployeeId(2L);
        when(inspectionMapper.selectById(8101L)).thenReturn(selfInspected);
        ServiceException separationEx = assertThrows(ServiceException.class,
                () -> service.verify(1L, 8101L, actionRequest(), "k"));
        assertEquals("复核人不得为检查人", separationEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, "COMPLETED"));
        service.verify(1L, 8101L, actionRequest(), "k");
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(8101L),
                eq(DormBaseConstants.BIZ_CHANGE_CONFIRM), anyString(), afterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_INSPECTION_VERIFY_REASON), eq(2L));
        assertTrue(afterCaptor.getValue().contains("\"status\":\"VERIFIED\""));
        assertTrue(afterCaptor.getValue().contains("\"inspectorEmployeeId\":7"));
        assertTrue(afterCaptor.getValue().contains("\"verifiedBy\":2"));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION), eq(8101L),
                eq(StatusLog.DIM_BUSINESS), eq("COMPLETED"), eq("VERIFIED"),
                eq(DormInspectionConstants.ACTION_VERIFY), eq(operator),
                eq(DormInspectionConstants.DEFAULT_INSPECTION_VERIFY_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION), eq("k"),
                anyString(), eq(8101L), eq(1L), eq(2L));

        clearInvocations(inspectionMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(inspectionMapper.update(isNull(), any())).thenReturn(0);
        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, "COMPLETED"));
        ServiceException casEx = assertThrows(ServiceException.class,
                () -> service.verify(1L, 8101L, actionRequest(), "k2"));
        assertEquals("检查记录已被他人修改或删除，请刷新后重试", casEx.getMessage());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(),
                any(), any(), any());
    }

    @Test
    void cancel_guardsAndHappyPath() {
        ServiceException nullEx = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 8101L, null, "k"));
        assertEquals("请求体不能为空", nullEx.getMessage());

        ServiceException missingEx = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 8101L, actionRequest(), "k"));
        assertEquals("检查记录不存在或无权访问", missingEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, "VERIFIED"));
        ServiceException verifiedEx = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 8101L, actionRequest(), "k"));
        assertEquals("已复核(VERIFIED)的检查记录不允许取消", verifiedEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, "CANCELLED"));
        ServiceException repeatedEx = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 8101L, actionRequest(), "k"));
        assertEquals("检查记录已取消，不允许重复取消", repeatedEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, "UNKNOWN"));
        ServiceException transitEx = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 8101L, actionRequest(), "k"));
        assertEquals("当前状态不允许取消检查记录", transitEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, "COMPLETED"));
        service.cancel(1L, 8101L, actionRequest(), "k");
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(8101L),
                eq(DormBaseConstants.BIZ_CHANGE_CANCEL), anyString(), afterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_INSPECTION_CANCEL_REASON), eq(2L));
        assertTrue(afterCaptor.getValue().contains("\"status\":\"CANCELLED\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION), eq(8101L),
                eq(StatusLog.DIM_BUSINESS), eq("COMPLETED"), eq("CANCELLED"),
                eq(DormInspectionConstants.ACTION_CANCEL), eq(operator),
                eq(DormInspectionConstants.DEFAULT_INSPECTION_CANCEL_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION), eq("k"),
                anyString(), eq(8101L), eq(1L), eq(2L));
    }

    @Test
    void pageAndDetail_companyIsolationResolveCompanyAndVoFormatting() {
        ServiceException mismatchEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 8101L, actionRequest(2L), "k"));
        assertEquals("请求体公司ID与路径公司ID不一致", mismatchEx.getMessage());

        ServiceException detailNoCompany = assertThrows(ServiceException.class,
                () -> service.detail(null, 8101L));
        assertEquals("缺少公司ID", detailNoCompany.getMessage());
        ServiceException detailNoId = assertThrows(ServiceException.class, () -> service.detail(1L, null));
        assertEquals("检查记录ID不能为空", detailNoId.getMessage());
        ServiceException detailMissing = assertThrows(ServiceException.class,
                () -> service.detail(1L, 8101L));
        assertEquals("检查记录不存在或无权访问", detailMissing.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 2L, "COMPLETED"));
        ServiceException detailCross = assertThrows(ServiceException.class,
                () -> service.detail(1L, 8101L));
        assertEquals("检查记录不存在或无权访问", detailCross.getMessage());

        DormInspection detailRow = inspection(8101L, 1L, "COMPLETED");
        detailRow.setTotalScore(new BigDecimal("18.00"));
        detailRow.setInspectionResult("PASSED");
        detailRow.setVerifiedBy(2L);
        detailRow.setVerifiedAt(LocalDateTime.of(2026, 7, 3, 8, 0));
        detailRow.setCreatedAt(LocalDateTime.of(2026, 7, 2, 9, 0));
        detailRow.setUpdatedAt(LocalDateTime.of(2026, 7, 2, 9, 30));
        when(inspectionMapper.selectById(8101L)).thenReturn(detailRow);
        DormInspectionVO vo = service.detail(1L, 8101L);
        assertEquals("8101", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-DI000009", vo.getInspectionNo());
        assertEquals("7101", vo.getPlanId());
        assertEquals("10", vo.getBuildingId());
        assertEquals("110", vo.getFloorId());
        assertEquals("210", vo.getRoomId());
        assertEquals("HYGIENE", vo.getInspectionType());
        assertEquals("2026-07-02 09:30:00", vo.getInspectionAt());
        assertEquals("7", vo.getInspectorEmployeeId());
        assertEquals("9", vo.getInspectedEmployeeId());
        assertEquals("18.00", vo.getTotalScore());
        assertEquals("PASSED", vo.getInspectionResult());
        assertEquals("总体良好", vo.getOverallRemark());
        assertEquals("2", vo.getVerifiedBy());
        assertEquals("2026-07-03 08:00:00", vo.getVerifiedAt());
        assertEquals("COMPLETED", vo.getStatus());
        assertEquals("2026-07-02 09:00:00", vo.getCreatedAt());
        assertEquals("2026-07-02 09:30:00", vo.getUpdatedAt());

        ServiceException pageNull = assertThrows(ServiceException.class, () -> service.page(null));
        assertEquals("查询条件不能为空", pageNull.getMessage());
        ServiceException pageNoCompany = assertThrows(ServiceException.class,
                () -> service.page(new DormInspectionQuery()));
        assertEquals("缺少公司ID", pageNoCompany.getMessage());

        DormInspectionQuery badType = new DormInspectionQuery();
        badType.setCompanyId(1L);
        badType.setInspectionType("bad");
        ServiceException badTypeEx = assertThrows(ServiceException.class, () -> service.page(badType));
        assertEquals("检查类型不正确：BAD", badTypeEx.getMessage());

        DormInspectionQuery badResult = new DormInspectionQuery();
        badResult.setCompanyId(1L);
        badResult.setInspectionResult("bad");
        ServiceException badResultEx = assertThrows(ServiceException.class, () -> service.page(badResult));
        assertEquals("检查结论不正确：BAD", badResultEx.getMessage());

        DormInspectionQuery badStatus = new DormInspectionQuery();
        badStatus.setCompanyId(1L);
        badStatus.setStatus("bad");
        ServiceException badStatusEx = assertThrows(ServiceException.class, () -> service.page(badStatus));
        assertEquals("检查记录状态不正确：BAD", badStatusEx.getMessage());

        when(inspectionMapper.selectPage(any(), any())).thenReturn(null);
        DormInspectionQuery emptyQuery = new DormInspectionQuery();
        emptyQuery.setCompanyId(1L);
        assertEquals(0, service.page(emptyQuery).getTotal());

        Page<DormInspection> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(detailRow));
        when(inspectionMapper.selectPage(any(), any())).thenReturn(page);
        DormInspectionQuery query = new DormInspectionQuery();
        query.setCompanyId(1L);
        query.setPlanId(7101L);
        query.setBuildingId(10L);
        query.setFloorId(110L);
        query.setRoomId(210L);
        query.setInspectionType("hygiene");
        query.setInspectionResult("passed");
        query.setStatus("completed");
        query.setInspectorEmployeeId(7L);
        query.setInspectionFrom(LocalDateTime.of(2026, 7, 1, 0, 0));
        query.setInspectionTo(LocalDateTime.of(2026, 7, 31, 23, 59));
        query.setKeyword("GAD-DI");
        var result = service.page(query);
        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        assertEquals("8101", result.getRecords().get(0).getId());
        verify(inspectionMapper, times(2)).selectPage(any(), any());
    }
}
