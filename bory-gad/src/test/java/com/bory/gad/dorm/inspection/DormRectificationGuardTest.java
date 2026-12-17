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
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.inspection.constants.DormInspectionConstants;
import com.bory.gad.dorm.inspection.domain.DormInspection;
import com.bory.gad.dorm.inspection.domain.DormInspectionResult;
import com.bory.gad.dorm.inspection.domain.DormRectification;
import com.bory.gad.dorm.inspection.dto.DormRectificationActionRequest;
import com.bory.gad.dorm.inspection.dto.DormRectificationCompleteRequest;
import com.bory.gad.dorm.inspection.dto.DormRectificationQuery;
import com.bory.gad.dorm.inspection.dto.DormRectificationStartRequest;
import com.bory.gad.dorm.inspection.dto.DormRectificationUpsertRequest;
import com.bory.gad.dorm.inspection.mapper.DormInspectionMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionResultMapper;
import com.bory.gad.dorm.inspection.mapper.DormRectificationMapper;
import com.bory.gad.dorm.inspection.service.impl.DormRectificationServiceImpl;
import com.bory.gad.dorm.inspection.service.impl.DormRectificationTxService;
import com.bory.gad.dorm.inspection.vo.DormRectificationVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * 宿舍整改任务守卫：人工创建(来源检查/结果归属/楼栋房间一致性/编号手工拒绝)、
 * 状态机(OPEN/IN_PROGRESS/OVERDUE/COMPLETED/VERIFIED/CANCELLED)、到期校验、验收人分离、
 * 历史/审计/幂等、跨公司隔离与 CAS。
 */
class DormRectificationGuardTest extends DormInspectionGuardTestBase {

    private DormRectificationMapper rectificationMapper;

    private DormInspectionMapper inspectionMapper;

    private DormInspectionResultMapper resultMapper;

    private DormBuildingMapper buildingMapper;

    private DormRoomMapper roomMapper;

    private IDormBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private BusinessNumberGenerator numberGenerator;

    private CompanyScopeResolver companyScopeResolver;

    private DormRectificationServiceImpl service;

    @BeforeEach
    void setUp() {
        rectificationMapper = mock(DormRectificationMapper.class);
        inspectionMapper = mock(DormInspectionMapper.class);
        resultMapper = mock(DormInspectionResultMapper.class);
        buildingMapper = mock(DormBuildingMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        businessHistoryService = mock(IDormBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        DormRectificationTxService realTx = new DormRectificationTxService(rectificationMapper,
                businessHistoryService, auditTrail, idempotencyGuard, numberGenerator);
        service = new DormRectificationServiceImpl(realTx, rectificationMapper, inspectionMapper,
                resultMapper, buildingMapper, roomMapper, idempotencyGuard, companyScopeResolver);

        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.requireKey("k3")).thenReturn("k3");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(eq(DormInspectionConstants.NUMBER_RECTIFICATION), isNull()))
                .thenReturn("GAD-DR000001");
        when(rectificationMapper.insert(any(DormRectification.class))).thenAnswer(invocation -> {
            DormRectification entity = invocation.getArgument(0);
            entity.setId(9101L);
            return 1;
        });
        when(rectificationMapper.update(isNull(), any())).thenReturn(1);
        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, 10L, 210L, "COMPLETED"));
        when(resultMapper.selectById(6101L)).thenReturn(result(6101L, 8101L));
        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 1L));
        when(roomMapper.selectById(210L)).thenReturn(room(210L, 1L, 10L));
    }

    private static DormBuilding building(long id, long companyId) {
        DormBuilding building = new DormBuilding();
        building.setId(id);
        building.setCompanyId(companyId);
        return building;
    }

    private static DormRoom room(long id, long companyId, long buildingId) {
        DormRoom room = new DormRoom();
        room.setId(id);
        room.setCompanyId(companyId);
        room.setBuildingId(buildingId);
        return room;
    }

    private static DormInspection inspection(long id, long companyId, long buildingId, long roomId,
                                             String status) {
        DormInspection inspection = new DormInspection();
        inspection.setId(id);
        inspection.setCompanyId(companyId);
        inspection.setInspectionNo("GAD-DI000009");
        inspection.setBuildingId(buildingId);
        inspection.setRoomId(roomId);
        inspection.setStatus(status);
        return inspection;
    }

    private static DormInspectionResult result(long id, long inspectionId) {
        DormInspectionResult result = new DormInspectionResult();
        result.setId(id);
        result.setInspectionId(inspectionId);
        return result;
    }

    private static DormRectification rectification(long id, long companyId, String status) {
        DormRectification rectification = new DormRectification();
        rectification.setId(id);
        rectification.setCompanyId(companyId);
        rectification.setRectificationNo("GAD-DR000009");
        rectification.setInspectionId(8101L);
        rectification.setInspectionResultId(6101L);
        rectification.setBuildingId(10L);
        rectification.setRoomId(210L);
        rectification.setIssueDescription("地面有积水");
        rectification.setCorrectiveAction("立即清理");
        rectification.setResponsibleEmployeeId(8L);
        rectification.setDueDate(LocalDate.of(2026, 7, 5));
        rectification.setStatus(status);
        return rectification;
    }

    private static DormRectificationUpsertRequest rectRequest() {
        DormRectificationUpsertRequest request = new DormRectificationUpsertRequest();
        request.setCompanyId(1L);
        request.setInspectionId(8101L);
        request.setInspectionResultId(6101L);
        request.setBuildingId(10L);
        request.setRoomId(null);
        request.setIssueDescription(" 地面有积水 ");
        request.setCorrectiveAction(" 立即清理 ");
        request.setResponsibleEmployeeId(8L);
        request.setDueDate(LocalDate.of(2026, 7, 5));
        return request;
    }

    private static DormRectificationActionRequest actionRequest() {
        return new DormRectificationActionRequest();
    }

    private static DormRectificationActionRequest actionRequest(long companyId) {
        DormRectificationActionRequest request = new DormRectificationActionRequest();
        request.setCompanyId(companyId);
        return request;
    }

    private static DormRectificationStartRequest startRequest() {
        return new DormRectificationStartRequest();
    }

    private static DormRectificationCompleteRequest completeRequest(String note) {
        DormRectificationCompleteRequest request = new DormRectificationCompleteRequest();
        request.setCompletionNote(note);
        return request;
    }

    @Test
    void create_guardsSourceInspectionResultBuildingAndRoom() {
        ServiceException nullEx = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertEquals("请求体不能为空", nullEx.getMessage());

        DormRectificationUpsertRequest manual = rectRequest();
        manual.setRectificationNo("GAD-DR999999");
        ServiceException manualEx = assertThrows(ServiceException.class, () -> service.create(manual, "k"));
        assertEquals("整改任务编号由系统生成，不允许手工指定", manualEx.getMessage());

        ServiceException noInspectionId = assertThrows(ServiceException.class,
                () -> service.create(withoutInspectionId(), "k"));
        assertEquals("检查记录ID不能为空", noInspectionId.getMessage());

        ServiceException noBuildingId = assertThrows(ServiceException.class,
                () -> service.create(withoutBuildingId(), "k"));
        assertEquals("楼栋ID不能为空", noBuildingId.getMessage());

        ServiceException blankIssue = assertThrows(ServiceException.class,
                () -> service.create(withoutIssueDescription(), "k"));
        assertEquals("问题描述不能为空", blankIssue.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(null);
        ServiceException inspectionMissing = assertThrows(ServiceException.class,
                () -> service.create(rectRequest(), "k"));
        assertEquals("来源检查记录不存在、无权访问或已取消", inspectionMissing.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 2L, 10L, 210L, "COMPLETED"));
        ServiceException inspectionCompany = assertThrows(ServiceException.class,
                () -> service.create(rectRequest(), "k"));
        assertEquals("来源检查记录不存在、无权访问或已取消", inspectionCompany.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, 10L, 210L, "CANCELLED"));
        ServiceException inspectionCancelled = assertThrows(ServiceException.class,
                () -> service.create(rectRequest(), "k"));
        assertEquals("来源检查记录不存在、无权访问或已取消", inspectionCancelled.getMessage());
        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, 10L, 210L, "COMPLETED"));

        when(resultMapper.selectById(6101L)).thenReturn(null);
        ServiceException resultMissing = assertThrows(ServiceException.class,
                () -> service.create(rectRequest(), "k"));
        assertEquals("检查结果明细不属于该检查记录", resultMissing.getMessage());

        when(resultMapper.selectById(6101L)).thenReturn(result(6101L, 8201L));
        ServiceException resultMismatch = assertThrows(ServiceException.class,
                () -> service.create(rectRequest(), "k"));
        assertEquals("检查结果明细不属于该检查记录", resultMismatch.getMessage());
        when(resultMapper.selectById(6101L)).thenReturn(result(6101L, 8101L));

        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 2L));
        ServiceException buildingCompany = assertThrows(ServiceException.class,
                () -> service.create(rectRequest(), "k"));
        assertEquals("楼栋不存在或无权访问", buildingCompany.getMessage());
        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 1L));

        DormRectificationUpsertRequest roomMismatch = rectRequest();
        roomMismatch.setRoomId(999L);
        ServiceException roomMismatchEx = assertThrows(ServiceException.class,
                () -> service.create(roomMismatch, "k"));
        assertEquals("整改房间与来源检查记录不一致", roomMismatchEx.getMessage());

        when(roomMapper.selectById(210L)).thenReturn(room(210L, 2L, 10L));
        ServiceException roomCompany = assertThrows(ServiceException.class,
                () -> service.create(rectRequest(), "k"));
        assertEquals("房间不存在或无权访问", roomCompany.getMessage());
        when(roomMapper.selectById(210L)).thenReturn(room(210L, 1L, 10L));

        verify(rectificationMapper, never()).insert(any(DormRectification.class));
    }

    private static DormRectificationUpsertRequest withoutInspectionId() {
        DormRectificationUpsertRequest request = rectRequest();
        request.setInspectionId(null);
        return request;
    }

    private static DormRectificationUpsertRequest withoutBuildingId() {
        DormRectificationUpsertRequest request = rectRequest();
        request.setBuildingId(null);
        return request;
    }

    private static DormRectificationUpsertRequest withoutIssueDescription() {
        DormRectificationUpsertRequest request = rectRequest();
        request.setIssueDescription("  ");
        return request;
    }

    @Test
    void create_validInheritsInspectionRoomAndWritesHistoryAuditIdempotency() {
        String id = service.create(rectRequest(), "k");
        assertEquals("9101", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);

        ArgumentCaptor<DormRectification> entityCaptor = ArgumentCaptor.forClass(DormRectification.class);
        verify(rectificationMapper).insert(entityCaptor.capture());
        DormRectification saved = entityCaptor.getValue();
        assertEquals("GAD-DR000001", saved.getRectificationNo());
        assertEquals("OPEN", saved.getStatus());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(8101L, saved.getInspectionId());
        assertEquals(6101L, saved.getInspectionResultId());
        assertEquals(10L, saved.getBuildingId());
        assertEquals(210L, saved.getRoomId());
        assertEquals("地面有积水", saved.getIssueDescription());
        assertEquals("立即清理", saved.getCorrectiveAction());
        assertEquals(8L, saved.getResponsibleEmployeeId());
        assertEquals(LocalDate.of(2026, 7, 5), saved.getDueDate());

        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(9101L),
                eq(DormBaseConstants.BIZ_CHANGE_CREATE), isNull(), afterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_RECTIFICATION_CREATE_REASON), eq(2L));
        assertTrue(afterCaptor.getValue().contains("\"rectificationNo\":\"GAD-DR000001\""));
        assertTrue(afterCaptor.getValue().contains("\"status\":\"OPEN\""));
        assertTrue(afterCaptor.getValue().contains("\"roomId\":210"));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_RECTIFICATION), eq(9101L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("OPEN"),
                eq(DormInspectionConstants.ACTION_CREATE), eq(operator),
                eq(DormInspectionConstants.DEFAULT_RECTIFICATION_CREATE_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_RECTIFICATION), eq("k"),
                anyString(), eq(9101L), eq(1L), eq(2L));
    }

    @Test
    void update_guardsReplayCasAndHappyPath() {
        ServiceException nullEx = assertThrows(ServiceException.class, () -> service.update(9101L, null, "k"));
        assertEquals("请求体不能为空", nullEx.getMessage());

        DormRectificationUpsertRequest manual = rectRequest();
        manual.setRectificationNo("GAD-DR999999");
        ServiceException manualEx = assertThrows(ServiceException.class,
                () -> service.update(9101L, manual, "k"));
        assertEquals("整改任务编号由系统生成，不允许手工指定", manualEx.getMessage());

        ServiceException missingEx = assertThrows(ServiceException.class,
                () -> service.update(9101L, rectRequest(), "k"));
        assertEquals("整改任务不存在或无权访问", missingEx.getMessage());

        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "OPEN"));

        DormRectificationUpsertRequest inspectionChange = rectRequest();
        inspectionChange.setInspectionId(8201L);
        ServiceException inspectionEx = assertThrows(ServiceException.class,
                () -> service.update(9101L, inspectionChange, "k"));
        assertEquals("来源检查记录不允许修改", inspectionEx.getMessage());

        DormRectificationUpsertRequest buildingChange = rectRequest();
        buildingChange.setBuildingId(11L);
        ServiceException buildingEx = assertThrows(ServiceException.class,
                () -> service.update(9101L, buildingChange, "k"));
        assertEquals("整改楼栋不允许修改", buildingEx.getMessage());

        DormRectificationUpsertRequest roomChange = rectRequest();
        roomChange.setRoomId(211L);
        ServiceException roomEx = assertThrows(ServiceException.class,
                () -> service.update(9101L, roomChange, "k"));
        assertEquals("整改房间不允许修改", roomEx.getMessage());

        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "COMPLETED"));
        ServiceException nonEditableEx = assertThrows(ServiceException.class,
                () -> service.update(9101L, rectRequest(), "k"));
        assertEquals("仅待处理/整改中/已逾期状态的整改任务可修改", nonEditableEx.getMessage());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(9L);
        clearInvocations(rectificationMapper);
        service.update(9101L, rectRequest(), "k2");
        verify(rectificationMapper, times(1)).selectById(9101L);
        verify(rectificationMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "OPEN"));
        DormRectificationUpsertRequest valid = rectRequest();
        valid.setIssueDescription(" 新问题描述 ");
        valid.setCorrectiveAction(" 更换管件 ");
        valid.setResponsibleEmployeeId(9L);
        valid.setDueDate(LocalDate.of(2026, 7, 6));
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        service.update(9101L, valid, "k");
        verify(rectificationMapper).update(isNull(), any());
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(9101L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_RECTIFICATION_UPDATE_REASON), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"issueDescription\":\"地面有积水\""));
        assertTrue(afterCaptor.getValue().contains("\"issueDescription\":\"新问题描述\""));
        assertTrue(afterCaptor.getValue().contains("\"correctiveAction\":\"更换管件\""));
        assertTrue(afterCaptor.getValue().contains("\"dueDate\":\"2026-07-06\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_RECTIFICATION), eq(9101L),
                eq(StatusLog.DIM_BUSINESS), eq("OPEN"), eq("OPEN"),
                eq(DormInspectionConstants.ACTION_UPDATE), eq(operator),
                eq(DormInspectionConstants.DEFAULT_RECTIFICATION_UPDATE_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_RECTIFICATION), eq("k"),
                anyString(), eq(9101L), eq(1L), eq(2L));

        clearInvocations(rectificationMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(rectificationMapper.update(isNull(), any())).thenReturn(0);
        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "OPEN"));
        ServiceException casEx = assertThrows(ServiceException.class,
                () -> service.update(9101L, rectRequest(), "k2"));
        assertEquals("整改任务已被他人修改或删除，请刷新后重试", casEx.getMessage());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(),
                any(), any(), any());
    }

    @Test
    void start_markOverdue_resume_guardsAndHappyPaths() {
        // start：IN_PROGRESS 重复开始 / COMPLETED 非法前置 / OPEN 成功
        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "IN_PROGRESS"));
        ServiceException repeatedStart = assertThrows(ServiceException.class,
                () -> service.start(1L, 9101L, startRequest(), "k"));
        assertEquals("整改任务已开始处理，不允许重复开始", repeatedStart.getMessage());

        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "COMPLETED"));
        ServiceException invalidStart = assertThrows(ServiceException.class,
                () -> service.start(1L, 9101L, startRequest(), "k"));
        assertEquals("仅待处理(OPEN)的整改任务可开始处理", invalidStart.getMessage());

        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "OPEN"));
        DormRectificationStartRequest start = new DormRectificationStartRequest();
        start.setResponsibleEmployeeId(9L);
        start.setCorrectiveAction(" 更换管件 ");
        service.start(1L, 9101L, start, "k");
        ArgumentCaptor<String> startBeforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> startAfterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(9101L),
                eq(DormBaseConstants.BIZ_CHANGE_STATUS), startBeforeCaptor.capture(), startAfterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_RECTIFICATION_START_REASON), eq(2L));
        assertTrue(startBeforeCaptor.getValue().contains("\"status\":\"OPEN\""));
        assertTrue(startAfterCaptor.getValue().contains("\"status\":\"IN_PROGRESS\""));
        assertTrue(startAfterCaptor.getValue().contains("\"responsibleEmployeeId\":9"));
        assertTrue(startAfterCaptor.getValue().contains("\"correctiveAction\":\"更换管件\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_RECTIFICATION), eq(9101L),
                eq(StatusLog.DIM_BUSINESS), eq("OPEN"), eq("IN_PROGRESS"),
                eq(DormInspectionConstants.ACTION_START), eq(operator),
                eq(DormInspectionConstants.DEFAULT_RECTIFICATION_START_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_RECTIFICATION), eq("k"),
                anyString(), eq(9101L), eq(1L), eq(2L));

        // markOverdue：OVERDUE 重复 / COMPLETED 非法 / 期限为空或未到期 / 昨日到期成功
        clearInvocations(rectificationMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "OVERDUE"));
        ServiceException repeatedOverdue = assertThrows(ServiceException.class,
                () -> service.markOverdue(1L, 9101L, actionRequest(), "k2"));
        assertEquals("整改任务已标记逾期，不允许重复标记", repeatedOverdue.getMessage());

        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "COMPLETED"));
        ServiceException invalidOverdue = assertThrows(ServiceException.class,
                () -> service.markOverdue(1L, 9101L, actionRequest(), "k2"));
        assertEquals("当前状态不允许标记逾期", invalidOverdue.getMessage());

        DormRectification noDue = rectification(9101L, 1L, "OPEN");
        noDue.setDueDate(null);
        when(rectificationMapper.selectById(9101L)).thenReturn(noDue);
        ServiceException nullDueEx = assertThrows(ServiceException.class,
                () -> service.markOverdue(1L, 9101L, actionRequest(), "k2"));
        assertEquals("整改任务未设置整改期限或尚未逾期，不能标记逾期", nullDueEx.getMessage());

        DormRectification futureDue = rectification(9101L, 1L, "OPEN");
        futureDue.setDueDate(LocalDate.now());
        when(rectificationMapper.selectById(9101L)).thenReturn(futureDue);
        ServiceException notDueEx = assertThrows(ServiceException.class,
                () -> service.markOverdue(1L, 9101L, actionRequest(), "k2"));
        assertEquals("整改任务未设置整改期限或尚未逾期，不能标记逾期", notDueEx.getMessage());

        DormRectification overdueDue = rectification(9101L, 1L, "OPEN");
        overdueDue.setDueDate(LocalDate.now().minusDays(1));
        when(rectificationMapper.selectById(9101L)).thenReturn(overdueDue);
        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        service.markOverdue(1L, 9101L, actionRequest(), "k2");
        ArgumentCaptor<String> overdueAfterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(9101L),
                eq(DormBaseConstants.BIZ_CHANGE_STATUS), anyString(), overdueAfterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_RECTIFICATION_MARK_OVERDUE_REASON), eq(2L));
        assertTrue(overdueAfterCaptor.getValue().contains("\"status\":\"OVERDUE\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_RECTIFICATION), eq(9101L),
                eq(StatusLog.DIM_BUSINESS), eq("OPEN"), eq("OVERDUE"),
                eq(DormInspectionConstants.ACTION_MARK_OVERDUE), eq(operator),
                eq(DormInspectionConstants.DEFAULT_RECTIFICATION_MARK_OVERDUE_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_RECTIFICATION), eq("k2"),
                anyString(), eq(9101L), eq(1L), eq(2L));

        // resume：IN_PROGRESS 重复恢复 / OPEN 非法 / OVERDUE 成功
        clearInvocations(rectificationMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "IN_PROGRESS"));
        ServiceException repeatedResume = assertThrows(ServiceException.class,
                () -> service.resume(1L, 9101L, actionRequest(), "k3"));
        assertEquals("整改任务已是整改中状态，不允许恢复", repeatedResume.getMessage());

        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "OPEN"));
        ServiceException invalidResume = assertThrows(ServiceException.class,
                () -> service.resume(1L, 9101L, actionRequest(), "k3"));
        assertEquals("仅已逾期(OVERDUE)的整改任务可恢复处理", invalidResume.getMessage());

        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "OVERDUE"));
        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        service.resume(1L, 9101L, actionRequest(), "k3");
        ArgumentCaptor<String> resumeAfterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(9101L),
                eq(DormBaseConstants.BIZ_CHANGE_STATUS), anyString(), resumeAfterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_RECTIFICATION_RESUME_REASON), eq(2L));
        assertTrue(resumeAfterCaptor.getValue().contains("\"status\":\"IN_PROGRESS\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_RECTIFICATION), eq(9101L),
                eq(StatusLog.DIM_BUSINESS), eq("OVERDUE"), eq("IN_PROGRESS"),
                eq(DormInspectionConstants.ACTION_RESUME), eq(operator),
                eq(DormInspectionConstants.DEFAULT_RECTIFICATION_RESUME_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_RECTIFICATION), eq("k3"),
                anyString(), eq(9101L), eq(1L), eq(2L));
    }

    @Test
    void complete_verify_cancel_guardsAndHappyPaths() {
        // complete
        ServiceException completeNull = assertThrows(ServiceException.class,
                () -> service.complete(1L, 9101L, null, "k"));
        assertEquals("请求体不能为空", completeNull.getMessage());

        ServiceException blankNote = assertThrows(ServiceException.class,
                () -> service.complete(1L, 9101L, completeRequest("  "), "k"));
        assertEquals("完成说明不能为空", blankNote.getMessage());

        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "COMPLETED"));
        ServiceException repeatedComplete = assertThrows(ServiceException.class,
                () -> service.complete(1L, 9101L, completeRequest("已完成清理"), "k"));
        assertEquals("整改任务已完成，不允许重复完成", repeatedComplete.getMessage());

        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "VERIFIED"));
        ServiceException invalidComplete = assertThrows(ServiceException.class,
                () -> service.complete(1L, 9101L, completeRequest("已完成清理"), "k"));
        assertEquals("当前状态不允许完成整改任务", invalidComplete.getMessage());

        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "OPEN"));
        service.complete(1L, 9101L, completeRequest(" 已完成清理 "), "k");
        ArgumentCaptor<String> completeAfterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(9101L),
                eq(DormBaseConstants.BIZ_CHANGE_COMPLETE), anyString(), completeAfterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_RECTIFICATION_COMPLETE_REASON), eq(2L));
        assertTrue(completeAfterCaptor.getValue().contains("\"status\":\"COMPLETED\""));
        assertTrue(completeAfterCaptor.getValue().contains("\"completionNote\":\"已完成清理\""));
        assertTrue(completeAfterCaptor.getValue().contains("\"completedAt\":"));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_RECTIFICATION), eq(9101L),
                eq(StatusLog.DIM_BUSINESS), eq("OPEN"), eq("COMPLETED"),
                eq(DormInspectionConstants.ACTION_COMPLETE), eq(operator),
                eq(DormInspectionConstants.DEFAULT_RECTIFICATION_COMPLETE_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_RECTIFICATION), eq("k"),
                anyString(), eq(9101L), eq(1L), eq(2L));

        // verify
        clearInvocations(rectificationMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "VERIFIED"));
        ServiceException repeatedVerify = assertThrows(ServiceException.class,
                () -> service.verify(1L, 9101L, actionRequest(), "k2"));
        assertEquals("整改任务已验收，不允许重复验收", repeatedVerify.getMessage());

        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "OPEN"));
        ServiceException invalidVerify = assertThrows(ServiceException.class,
                () -> service.verify(1L, 9101L, actionRequest(), "k2"));
        assertEquals("仅已完成(COMPLETED)的整改任务可验收", invalidVerify.getMessage());

        DormRectification selfResponsible = rectification(9101L, 1L, "COMPLETED");
        selfResponsible.setResponsibleEmployeeId(2L);
        when(rectificationMapper.selectById(9101L)).thenReturn(selfResponsible);
        ServiceException separationEx = assertThrows(ServiceException.class,
                () -> service.verify(1L, 9101L, actionRequest(), "k2"));
        assertEquals("验收人不得为整改责任人", separationEx.getMessage());

        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "COMPLETED"));
        service.verify(1L, 9101L, actionRequest(), "k2");
        ArgumentCaptor<String> verifyAfterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(9101L),
                eq(DormBaseConstants.BIZ_CHANGE_CONFIRM), anyString(), verifyAfterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_RECTIFICATION_VERIFY_REASON), eq(2L));
        assertTrue(verifyAfterCaptor.getValue().contains("\"status\":\"VERIFIED\""));
        assertTrue(verifyAfterCaptor.getValue().contains("\"verifiedBy\":2"));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_RECTIFICATION), eq(9101L),
                eq(StatusLog.DIM_BUSINESS), eq("COMPLETED"), eq("VERIFIED"),
                eq(DormInspectionConstants.ACTION_VERIFY), eq(operator),
                eq(DormInspectionConstants.DEFAULT_RECTIFICATION_VERIFY_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_RECTIFICATION), eq("k2"),
                anyString(), eq(9101L), eq(1L), eq(2L));

        // cancel
        clearInvocations(rectificationMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "CANCELLED"));
        ServiceException repeatedCancel = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 9101L, actionRequest(), "k3"));
        assertEquals("整改任务已取消，不允许重复取消", repeatedCancel.getMessage());

        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "COMPLETED"));
        ServiceException completedCancel = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 9101L, actionRequest(), "k3"));
        assertEquals("已完成(COMPLETED)的整改任务不允许取消", completedCancel.getMessage());

        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "VERIFIED"));
        ServiceException verifiedCancel = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 9101L, actionRequest(), "k3"));
        assertEquals("已验收(VERIFIED)的整改任务不允许取消", verifiedCancel.getMessage());

        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "UNKNOWN"));
        ServiceException invalidCancel = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 9101L, actionRequest(), "k3"));
        assertEquals("当前状态不允许取消整改任务", invalidCancel.getMessage());

        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "OPEN"));
        service.cancel(1L, 9101L, actionRequest(), "k3");
        ArgumentCaptor<String> cancelAfterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(9101L),
                eq(DormBaseConstants.BIZ_CHANGE_CANCEL), anyString(), cancelAfterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_RECTIFICATION_CANCEL_REASON), eq(2L));
        assertTrue(cancelAfterCaptor.getValue().contains("\"status\":\"CANCELLED\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_RECTIFICATION), eq(9101L),
                eq(StatusLog.DIM_BUSINESS), eq("OPEN"), eq("CANCELLED"),
                eq(DormInspectionConstants.ACTION_CANCEL), eq(operator),
                eq(DormInspectionConstants.DEFAULT_RECTIFICATION_CANCEL_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_RECTIFICATION), eq("k3"),
                anyString(), eq(9101L), eq(1L), eq(2L));
    }

    @Test
    void crossCompany_resolveMismatch_casAndReplay() {
        ServiceException detailNoCompany = assertThrows(ServiceException.class, () -> service.detail(null, 9101L));
        assertEquals("缺少公司ID", detailNoCompany.getMessage());
        ServiceException detailNoId = assertThrows(ServiceException.class, () -> service.detail(1L, null));
        assertEquals("整改任务ID不能为空", detailNoId.getMessage());
        ServiceException detailMissing = assertThrows(ServiceException.class, () -> service.detail(1L, 9101L));
        assertEquals("整改任务不存在或无权访问", detailMissing.getMessage());

        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 2L, "OPEN"));
        ServiceException detailCross = assertThrows(ServiceException.class, () -> service.detail(1L, 9101L));
        assertEquals("整改任务不存在或无权访问", detailCross.getMessage());

        ServiceException resolveMismatch = assertThrows(ServiceException.class,
                () -> service.start(1L, 9101L, startRequestWithCompany(2L), "k"));
        assertEquals("请求体公司ID与路径公司ID不一致", resolveMismatch.getMessage());

        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "OPEN"));
        ServiceException pathCross = assertThrows(ServiceException.class,
                () -> service.start(2L, 9101L, startRequest(), "k"));
        assertEquals("整改任务不存在或无权访问", pathCross.getMessage());

        DormRectificationUpsertRequest updateCross = rectRequest();
        updateCross.setCompanyId(2L);
        ServiceException updateCrossEx = assertThrows(ServiceException.class,
                () -> service.update(9101L, updateCross, "k"));
        assertEquals("整改任务不存在或无权访问", updateCrossEx.getMessage());

        clearInvocations(rectificationMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(rectificationMapper.update(isNull(), any())).thenReturn(0);
        when(rectificationMapper.selectById(9101L)).thenReturn(rectification(9101L, 1L, "OPEN"));
        ServiceException casEx = assertThrows(ServiceException.class,
                () -> service.start(1L, 9101L, startRequest(), "k2"));
        assertEquals("整改任务已被他人修改或删除，请刷新后重试", casEx.getMessage());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(),
                any(), any(), any());
        when(rectificationMapper.update(isNull(), any())).thenReturn(1);

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(55L);
        clearInvocations(rectificationMapper, inspectionMapper, businessHistoryService, auditTrail,
                idempotencyGuard);
        assertEquals("55", service.create(rectRequest(), "k2"));
        verify(rectificationMapper, never()).insert(any(DormRectification.class));
        verify(inspectionMapper, never()).selectById(any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        clearInvocations(rectificationMapper, businessHistoryService, auditTrail, idempotencyGuard);
        service.start(1L, 9101L, startRequest(), "k3");
        verify(rectificationMapper, never()).selectById(any());
        verify(rectificationMapper, never()).update(any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private static DormRectificationStartRequest startRequestWithCompany(long companyId) {
        DormRectificationStartRequest request = new DormRectificationStartRequest();
        request.setCompanyId(companyId);
        return request;
    }

    @Test
    void pageAndDetail_voFormatting() {
        ServiceException pageNull = assertThrows(ServiceException.class, () -> service.page(null));
        assertEquals("查询条件不能为空", pageNull.getMessage());
        ServiceException pageNoCompany = assertThrows(ServiceException.class,
                () -> service.page(new DormRectificationQuery()));
        assertEquals("缺少公司ID", pageNoCompany.getMessage());

        DormRectificationQuery badStatus = new DormRectificationQuery();
        badStatus.setCompanyId(1L);
        badStatus.setStatus("bad");
        ServiceException badStatusEx = assertThrows(ServiceException.class, () -> service.page(badStatus));
        assertEquals("整改任务状态不正确：BAD", badStatusEx.getMessage());

        when(rectificationMapper.selectPage(any(), any())).thenReturn(null);
        DormRectificationQuery emptyQuery = new DormRectificationQuery();
        emptyQuery.setCompanyId(1L);
        assertEquals(0, service.page(emptyQuery).getTotal());

        DormRectification row = rectification(9101L, 1L, "COMPLETED");
        row.setRectificationNo("GAD-DR000009");
        row.setCompletedAt(LocalDateTime.of(2026, 7, 6, 10, 0));
        row.setCompletionNote("已完成清理");
        row.setVerifiedBy(3L);
        row.setVerifiedAt(LocalDateTime.of(2026, 7, 7, 9, 0));
        row.setCreatedAt(LocalDateTime.of(2026, 7, 2, 11, 0));
        row.setUpdatedAt(LocalDateTime.of(2026, 7, 6, 10, 0));
        Page<DormRectification> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(row));
        when(rectificationMapper.selectPage(any(), any())).thenReturn(page);

        DormRectificationQuery query = new DormRectificationQuery();
        query.setCompanyId(1L);
        query.setInspectionId(8101L);
        query.setRoomId(210L);
        query.setResponsibleEmployeeId(8L);
        query.setStatus("open");
        query.setDueFrom(LocalDate.of(2026, 7, 1));
        query.setDueTo(LocalDate.of(2026, 7, 31));
        query.setKeyword("GAD-DR");
        var result = service.page(query);
        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        DormRectificationVO pageVo = result.getRecords().get(0);
        assertEquals("9101", pageVo.getId());
        assertEquals("COMPLETED", pageVo.getStatus());
        verify(rectificationMapper, times(2)).selectPage(any(), any());

        when(rectificationMapper.selectById(9101L)).thenReturn(row);
        DormRectificationVO vo = service.detail(1L, 9101L);
        assertEquals("9101", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-DR000009", vo.getRectificationNo());
        assertEquals("8101", vo.getInspectionId());
        assertEquals("6101", vo.getInspectionResultId());
        assertEquals("10", vo.getBuildingId());
        assertEquals("210", vo.getRoomId());
        assertEquals("地面有积水", vo.getIssueDescription());
        assertEquals("立即清理", vo.getCorrectiveAction());
        assertEquals("8", vo.getResponsibleEmployeeId());
        assertEquals("2026-07-05", vo.getDueDate());
        assertEquals("2026-07-06 10:00:00", vo.getCompletedAt());
        assertEquals("已完成清理", vo.getCompletionNote());
        assertEquals("3", vo.getVerifiedBy());
        assertEquals("2026-07-07 09:00:00", vo.getVerifiedAt());
        assertEquals("COMPLETED", vo.getStatus());
        assertEquals("2026-07-02 11:00:00", vo.getCreatedAt());
        assertEquals("2026-07-06 10:00:00", vo.getUpdatedAt());
    }
}
