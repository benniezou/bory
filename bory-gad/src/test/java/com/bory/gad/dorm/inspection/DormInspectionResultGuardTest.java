package com.bory.gad.dorm.inspection;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.inspection.constants.DormInspectionConstants;
import com.bory.gad.dorm.inspection.domain.DormInspection;
import com.bory.gad.dorm.inspection.domain.DormInspectionItem;
import com.bory.gad.dorm.inspection.domain.DormInspectionPlan;
import com.bory.gad.dorm.inspection.domain.DormInspectionResult;
import com.bory.gad.dorm.inspection.dto.DormInspectionResultQuery;
import com.bory.gad.dorm.inspection.dto.DormInspectionResultReplaceRequest;
import com.bory.gad.dorm.inspection.dto.DormInspectionResultRequest;
import com.bory.gad.dorm.inspection.mapper.DormInspectionItemMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionPlanMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionResultMapper;
import com.bory.gad.dorm.inspection.service.impl.DormInspectionResultServiceImpl;
import com.bory.gad.dorm.inspection.service.impl.DormInspectionResultTxService;
import com.bory.gad.dorm.inspection.vo.DormInspectionResultVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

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
 * 宿舍检查结果明细守卫：仅 DRAFT 检查记录可维护结果、检查项目归属/跨公司校验、得分上限与评分必填、
 * FAIL/需整改必填问题描述、同记录同项目唯一、整体替换、快照默认值、跨公司隔离与 CAS/幂等重放。
 */
class DormInspectionResultGuardTest extends DormInspectionGuardTestBase {

    private static final String DRAFT_ONLY = "仅草稿(DRAFT)状态的检查记录可维护结果明细";

    private DormInspectionResultMapper resultMapper;

    private DormInspectionMapper inspectionMapper;

    private DormInspectionItemMapper itemMapper;

    private DormInspectionPlanMapper planMapper;

    private IDormBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private DormInspectionResultServiceImpl service;

    @BeforeEach
    void setUp() {
        resultMapper = mock(DormInspectionResultMapper.class);
        inspectionMapper = mock(DormInspectionMapper.class);
        itemMapper = mock(DormInspectionItemMapper.class);
        planMapper = mock(DormInspectionPlanMapper.class);
        businessHistoryService = mock(IDormBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        DormInspectionResultTxService realTx = new DormInspectionResultTxService(resultMapper,
                businessHistoryService, auditTrail, idempotencyGuard);
        service = new DormInspectionResultServiceImpl(realTx, resultMapper, inspectionMapper, itemMapper,
                planMapper, idempotencyGuard, companyScopeResolver);

        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.requireKey("k3")).thenReturn("k3");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(resultMapper.insert(any(DormInspectionResult.class))).thenAnswer(invocation -> {
            DormInspectionResult entity = invocation.getArgument(0);
            entity.setId(6101L);
            return 1;
        });
        when(resultMapper.update(isNull(), any())).thenReturn(1);
        when(resultMapper.delete(any())).thenReturn(1);
        when(resultMapper.selectCount(any())).thenReturn(0L);
        when(resultMapper.selectList(any())).thenAnswer(invocation -> new ArrayList<>());
        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, 7101L, "DRAFT"));
        when(itemMapper.selectById(7201L)).thenReturn(
                item(7201L, 7101L, "地面卫生", 0, new BigDecimal("10.00")));
        when(itemMapper.selectById(7202L)).thenReturn(item(7202L, 7101L, "安全通道", 0, null));
        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L));
    }

    private static DormInspectionPlan plan(long id, long companyId) {
        DormInspectionPlan plan = new DormInspectionPlan();
        plan.setId(id);
        plan.setCompanyId(companyId);
        plan.setStatus("ACTIVE");
        return plan;
    }

    private static DormInspection inspection(long id, long companyId, Long planId, String status) {
        DormInspection inspection = new DormInspection();
        inspection.setId(id);
        inspection.setCompanyId(companyId);
        inspection.setInspectionNo("GAD-DI000009");
        inspection.setPlanId(planId);
        inspection.setStatus(status);
        return inspection;
    }

    private static DormInspectionItem item(long id, long planId, String name, int scoringEnabled,
                                           BigDecimal maxScore) {
        DormInspectionItem item = new DormInspectionItem();
        item.setId(id);
        item.setPlanId(planId);
        item.setItemCode("IT-" + id);
        item.setItemName(name);
        item.setItemCategory("HYGIENE");
        item.setScoringEnabled(scoringEnabled);
        item.setMaxScore(maxScore);
        item.setRequiredFlag(0);
        item.setStatus("ACTIVE");
        return item;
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
        result.setCreatedAt(LocalDateTime.of(2026, 7, 1, 10, 0));
        return result;
    }

    private static DormInspectionResultRequest resultRequest(long itemId) {
        DormInspectionResultRequest request = new DormInspectionResultRequest();
        request.setCompanyId(1L);
        request.setInspectionId(8101L);
        request.setInspectionItemId(itemId);
        request.setResultValue("pass");
        return request;
    }

    @Test
    void add_validatesInspectionItemAndResultFields() {
        ServiceException nullEx = assertThrows(ServiceException.class, () -> service.add(null, "k"));
        assertEquals("请求体不能为空", nullEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, 7101L, "COMPLETED"));
        ServiceException draftEx = assertThrows(ServiceException.class,
                () -> service.add(resultRequest(7201L), "k"));
        assertEquals(DRAFT_ONLY, draftEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 2L, 7101L, "DRAFT"));
        ServiceException inspectionCompanyEx = assertThrows(ServiceException.class,
                () -> service.add(resultRequest(7201L), "k"));
        assertEquals("检查记录不存在或无权访问", inspectionCompanyEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(null);
        ServiceException inspectionMissingEx = assertThrows(ServiceException.class,
                () -> service.add(resultRequest(7201L), "k"));
        assertEquals("检查记录不存在或无权访问", inspectionMissingEx.getMessage());
        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, 7101L, "DRAFT"));

        when(itemMapper.selectById(7201L)).thenReturn(null);
        ServiceException itemMissingEx = assertThrows(ServiceException.class,
                () -> service.add(resultRequest(7201L), "k"));
        assertEquals("检查项目不存在或无权访问", itemMissingEx.getMessage());

        when(itemMapper.selectById(7201L)).thenReturn(
                item(7201L, 7101L, "地面卫生", 0, new BigDecimal("10.00")));
        when(planMapper.selectById(7101L)).thenReturn(null);
        ServiceException itemPlanMissingEx = assertThrows(ServiceException.class,
                () -> service.add(resultRequest(7201L), "k"));
        assertEquals("检查项目不存在或无权访问", itemPlanMissingEx.getMessage());

        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 2L));
        ServiceException itemPlanCompanyEx = assertThrows(ServiceException.class,
                () -> service.add(resultRequest(7201L), "k"));
        assertEquals("检查项目不存在或无权访问", itemPlanCompanyEx.getMessage());
        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L));

        when(itemMapper.selectById(7201L)).thenReturn(item(7201L, 7102L, "地面卫生", 0, null));
        when(planMapper.selectById(7102L)).thenReturn(plan(7102L, 1L));
        ServiceException planMismatchEx = assertThrows(ServiceException.class,
                () -> service.add(resultRequest(7201L), "k"));
        assertEquals("检查项目不属于该检查计划", planMismatchEx.getMessage());
        when(itemMapper.selectById(7201L)).thenReturn(
                item(7201L, 7101L, "地面卫生", 0, new BigDecimal("10.00")));

        DormInspectionResultRequest noValue = resultRequest(7201L);
        noValue.setResultValue(null);
        ServiceException valueNullEx = assertThrows(ServiceException.class,
                () -> service.add(noValue, "k"));
        assertEquals("检查结果不能为空", valueNullEx.getMessage());

        DormInspectionResultRequest badValue = resultRequest(7201L);
        badValue.setResultValue("bad");
        ServiceException valueBadEx = assertThrows(ServiceException.class,
                () -> service.add(badValue, "k"));
        assertEquals("检查结果不正确：BAD", valueBadEx.getMessage());

        DormInspectionResultRequest negativeScore = resultRequest(7201L);
        negativeScore.setScore(new BigDecimal("-1"));
        ServiceException scoreEx = assertThrows(ServiceException.class,
                () -> service.add(negativeScore, "k"));
        assertEquals("得分不能为负数", scoreEx.getMessage());

        DormInspectionResultRequest overMax = resultRequest(7201L);
        overMax.setScore(new BigDecimal("11"));
        ServiceException maxScoreEx = assertThrows(ServiceException.class,
                () -> service.add(overMax, "k"));
        assertEquals("得分不能超过检查项目最高分", maxScoreEx.getMessage());

        when(itemMapper.selectById(7202L)).thenReturn(
                item(7202L, 7101L, "安全通道", 1, new BigDecimal("5.00")));
        DormInspectionResultRequest scoreRequired = resultRequest(7202L);
        ServiceException scoringEx = assertThrows(ServiceException.class,
                () -> service.add(scoreRequired, "k"));
        assertEquals("启用评分的检查项目必须填写得分", scoringEx.getMessage());
        when(itemMapper.selectById(7202L)).thenReturn(item(7202L, 7101L, "安全通道", 0, null));

        DormInspectionResultRequest failNoFinding = resultRequest(7201L);
        failNoFinding.setResultValue("fail");
        ServiceException failEx = assertThrows(ServiceException.class,
                () -> service.add(failNoFinding, "k"));
        assertEquals("检查结果为不合格(FAIL)时必须填写问题描述", failEx.getMessage());

        DormInspectionResultRequest rectNoFinding = resultRequest(7201L);
        rectNoFinding.setRectificationRequired(1);
        ServiceException rectEx = assertThrows(ServiceException.class,
                () -> service.add(rectNoFinding, "k"));
        assertEquals("需整改时必须填写问题描述", rectEx.getMessage());

        DormInspectionResultRequest badRectFlag = resultRequest(7201L);
        badRectFlag.setRectificationRequired(2);
        ServiceException flagEx = assertThrows(ServiceException.class,
                () -> service.add(badRectFlag, "k"));
        assertEquals("是否需整改只能为 0 或 1", flagEx.getMessage());

        when(resultMapper.selectCount(any())).thenReturn(1L);
        ServiceException duplicateEx = assertThrows(ServiceException.class,
                () -> service.add(resultRequest(7201L), "k"));
        assertEquals("该检查项目结果已存在", duplicateEx.getMessage());
        when(resultMapper.selectCount(any())).thenReturn(0L);

        verify(resultMapper, never()).insert(any(DormInspectionResult.class));
    }

    @Test
    void add_validDefaultsSnapshotAndFindingWritesHistoryAuditIdempotency() {
        DormInspectionResultRequest request = resultRequest(7201L);
        request.setItemNameSnapshot("  ");
        String id = service.add(request, "k");
        assertEquals("6101", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);

        ArgumentCaptor<DormInspectionResult> entityCaptor = ArgumentCaptor.forClass(DormInspectionResult.class);
        verify(resultMapper).insert(entityCaptor.capture());
        DormInspectionResult saved = entityCaptor.getValue();
        assertEquals(8101L, saved.getInspectionId());
        assertEquals(7201L, saved.getInspectionItemId());
        assertEquals("地面卫生", saved.getItemNameSnapshot());
        assertEquals("PASS", saved.getResultValue());
        assertNull(saved.getScore());
        assertNull(saved.getFindingDescription());
        assertEquals(0, saved.getRectificationRequired());

        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(8101L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_RESULT_ADD_REASON), eq(2L));
        assertEquals("[]", beforeCaptor.getValue());
        assertTrue(afterCaptor.getValue().contains("\"resultValue\":\"PASS\""));
        assertTrue(afterCaptor.getValue().contains("\"itemNameSnapshot\":\"地面卫生\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION_RESULT), eq(8101L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"),
                eq(DormInspectionConstants.ACTION_ADD), eq(operator),
                eq(DormInspectionConstants.DEFAULT_RESULT_ADD_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION_RESULT), eq("k"),
                anyString(), eq(6101L), eq(1L), eq(2L));

        clearInvocations(resultMapper, businessHistoryService, auditTrail, idempotencyGuard);
        DormInspectionResultRequest fail = resultRequest(7202L);
        fail.setResultValue("fail");
        fail.setFindingDescription(" 通道堵塞 ");
        fail.setRectificationRequired(1);
        assertEquals("6101", service.add(fail, "k2"));
        ArgumentCaptor<DormInspectionResult> failCaptor = ArgumentCaptor.forClass(DormInspectionResult.class);
        verify(resultMapper).insert(failCaptor.capture());
        DormInspectionResult failSaved = failCaptor.getValue();
        assertEquals("FAIL", failSaved.getResultValue());
        assertEquals("通道堵塞", failSaved.getFindingDescription());
        assertEquals(1, failSaved.getRectificationRequired());
        assertEquals("安全通道", failSaved.getItemNameSnapshot());
        ArgumentCaptor<String> failAfterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(8101L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), eq("[]"), failAfterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_RESULT_ADD_REASON), eq(2L));
        assertTrue(failAfterCaptor.getValue().contains("\"resultValue\":\"FAIL\""));
        assertTrue(failAfterCaptor.getValue().contains("\"findingDescription\":\"通道堵塞\""));
    }

    @Test
    void update_guardsReplayCasAndHappyPath() {
        ServiceException nullEx = assertThrows(ServiceException.class, () -> service.update(6201L, null, "k"));
        assertEquals("请求体不能为空", nullEx.getMessage());

        ServiceException missingEx = assertThrows(ServiceException.class,
                () -> service.update(6201L, resultRequest(7201L), "k"));
        assertEquals("检查结果明细不存在或无权访问", missingEx.getMessage());

        when(resultMapper.selectById(6201L)).thenReturn(
                result(6201L, 8101L, 7201L, "地面卫生", "PASS", null, null, 0));
        DormInspectionResultRequest changedInspection = resultRequest(7201L);
        changedInspection.setInspectionId(9999L);
        ServiceException inspectionChangeEx = assertThrows(ServiceException.class,
                () -> service.update(6201L, changedInspection, "k"));
        assertEquals("检查结果明细所属检查记录不允许修改", inspectionChangeEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 2L, 7101L, "DRAFT"));
        ServiceException crossCompanyEx = assertThrows(ServiceException.class,
                () -> service.update(6201L, resultRequest(7201L), "k"));
        assertEquals("检查结果明细不存在或无权访问", crossCompanyEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, 7101L, "COMPLETED"));
        ServiceException draftEx = assertThrows(ServiceException.class,
                () -> service.update(6201L, resultRequest(7201L), "k"));
        assertEquals(DRAFT_ONLY, draftEx.getMessage());
        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, 7101L, "DRAFT"));

        when(resultMapper.selectCount(any())).thenReturn(1L);
        ServiceException duplicateEx = assertThrows(ServiceException.class,
                () -> service.update(6201L, resultRequest(7201L), "k"));
        assertEquals("该检查项目结果已存在", duplicateEx.getMessage());
        when(resultMapper.selectCount(any())).thenReturn(0L);

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(7L);
        clearInvocations(resultMapper);
        service.update(6201L, resultRequest(7201L), "k2");
        verify(resultMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        DormInspectionResult current = result(6201L, 8101L, 7201L, "地面卫生", "PASS", null, null, 0);
        when(resultMapper.selectById(6201L)).thenReturn(current);
        when(resultMapper.selectList(any())).thenReturn(new ArrayList<>(List.of(current)));
        DormInspectionResultRequest valid = resultRequest(7201L);
        valid.setResultValue("fail");
        valid.setFindingDescription(" 有垃圾 ");
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        service.update(6201L, valid, "k");
        verify(resultMapper).update(isNull(), any());
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(8101L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_RESULT_UPDATE_REASON), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"resultValue\":\"PASS\""));
        assertTrue(afterCaptor.getValue().contains("\"resultValue\":\"FAIL\""));
        assertTrue(afterCaptor.getValue().contains("\"findingDescription\":\"有垃圾\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION_RESULT), eq(8101L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"),
                eq(DormInspectionConstants.ACTION_UPDATE), eq(operator),
                eq(DormInspectionConstants.DEFAULT_RESULT_UPDATE_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION_RESULT), eq("k"),
                anyString(), eq(6201L), eq(1L), eq(2L));

        clearInvocations(resultMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(resultMapper.update(isNull(), any())).thenReturn(0);
        ServiceException casEx = assertThrows(ServiceException.class,
                () -> service.update(6201L, resultRequest(7201L), "k2"));
        assertEquals("检查结果明细已被他人修改或删除，请刷新后重试", casEx.getMessage());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(),
                any(), any(), any());
    }

    @Test
    void delete_guardsReplayAndHappyPath() {
        ServiceException missingEx = assertThrows(ServiceException.class,
                () -> service.delete(1L, 6201L, "k"));
        assertEquals("检查结果明细不存在或无权访问", missingEx.getMessage());

        DormInspectionResult current = result(6201L, 8101L, 7201L, "地面卫生", "PASS", null, null, 0);
        when(resultMapper.selectById(6201L)).thenReturn(current);
        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 2L, 7101L, "DRAFT"));
        ServiceException crossEx = assertThrows(ServiceException.class, () -> service.delete(1L, 6201L, "k"));
        assertEquals("检查结果明细不存在或无权访问", crossEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, 7101L, "COMPLETED"));
        ServiceException draftEx = assertThrows(ServiceException.class, () -> service.delete(1L, 6201L, "k"));
        assertEquals(DRAFT_ONLY, draftEx.getMessage());
        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, 7101L, "DRAFT"));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(7L);
        clearInvocations(resultMapper);
        service.delete(1L, 6201L, "k2");
        verify(resultMapper, never()).delete(any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(resultMapper.selectList(any())).thenReturn(new ArrayList<>(List.of(current)));
        service.delete(1L, 6201L, "k");
        verify(resultMapper).delete(any());
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(8101L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_RESULT_DELETE_REASON), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"resultValue\":\"PASS\""));
        assertEquals("[]", afterCaptor.getValue());
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION_RESULT), eq(8101L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"),
                eq(DormInspectionConstants.ACTION_DELETE), eq(operator),
                eq(DormInspectionConstants.DEFAULT_RESULT_DELETE_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION_RESULT), eq("k"),
                anyString(), eq(6201L), eq(1L), eq(2L));
    }

    @Test
    void replace_guardsReplayAndHappyPath() {
        ServiceException nullEx = assertThrows(ServiceException.class, () -> service.replace(null, "k"));
        assertEquals("请求体不能为空", nullEx.getMessage());

        DormInspectionResultReplaceRequest nullItemRequest = new DormInspectionResultReplaceRequest();
        nullItemRequest.setCompanyId(1L);
        nullItemRequest.setInspectionId(8101L);
        nullItemRequest.setItems(Arrays.asList((DormInspectionResultRequest) null));
        ServiceException nullItemEx = assertThrows(ServiceException.class,
                () -> service.replace(nullItemRequest, "k"));
        assertEquals("检查结果明细不能为空", nullItemEx.getMessage());

        DormInspectionResultReplaceRequest duplicateRequest = new DormInspectionResultReplaceRequest();
        duplicateRequest.setCompanyId(1L);
        duplicateRequest.setInspectionId(8101L);
        duplicateRequest.setItems(List.of(resultRequest(7201L), resultRequest(7201L)));
        ServiceException duplicateEx = assertThrows(ServiceException.class,
                () -> service.replace(duplicateRequest, "k"));
        assertEquals("检查项目结果重复：7201", duplicateEx.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, 7101L, "COMPLETED"));
        ServiceException draftEx = assertThrows(ServiceException.class,
                () -> service.replace(duplicateRequest, "k"));
        assertEquals(DRAFT_ONLY, draftEx.getMessage());
        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, 7101L, "DRAFT"));

        DormInspectionResult old = result(6201L, 8101L, 7201L, "地面卫生", "PASS", null, null, 0);
        when(resultMapper.selectList(any())).thenReturn(new ArrayList<>(List.of(old)));
        DormInspectionResultReplaceRequest request = new DormInspectionResultReplaceRequest();
        request.setCompanyId(1L);
        request.setInspectionId(8101L);
        DormInspectionResultRequest failItem = resultRequest(7202L);
        failItem.setResultValue("fail");
        failItem.setFindingDescription(" 通道堵塞 ");
        request.setItems(List.of(resultRequest(7201L), failItem));
        assertEquals(2, service.replace(request, "k"));
        verify(resultMapper).delete(any());
        verify(resultMapper, times(2)).insert(any(DormInspectionResult.class));
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(8101L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_RESULT_REPLACE_REASON), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"resultValue\":\"PASS\""));
        assertTrue(afterCaptor.getValue().contains("\"resultValue\":\"FAIL\""));
        assertTrue(afterCaptor.getValue().contains("\"findingDescription\":\"通道堵塞\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION_RESULT), eq(8101L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"),
                eq(DormInspectionConstants.ACTION_REPLACE), eq(operator),
                eq(DormInspectionConstants.DEFAULT_RESULT_REPLACE_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION_RESULT), eq("k"),
                anyString(), eq(8101L), eq(1L), eq(2L));

        clearInvocations(resultMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(resultMapper.selectList(any())).thenAnswer(invocation -> new ArrayList<>());
        DormInspectionResultReplaceRequest emptyRequest = new DormInspectionResultReplaceRequest();
        emptyRequest.setCompanyId(1L);
        emptyRequest.setInspectionId(8101L);
        emptyRequest.setItems(List.of());
        assertEquals(0, service.replace(emptyRequest, "k2"));
        verify(resultMapper).delete(any());
        verify(resultMapper, never()).insert(any(DormInspectionResult.class));
        ArgumentCaptor<String> emptyAfterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(8101L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), eq("[]"), emptyAfterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_RESULT_REPLACE_REASON), eq(2L));
        assertEquals("[]", emptyAfterCaptor.getValue());
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION_RESULT), eq("k2"),
                anyString(), eq(8101L), eq(1L), eq(2L));

        clearInvocations(resultMapper, idempotencyGuard);
        when(resultMapper.selectList(any())).thenAnswer(invocation -> new ArrayList<>());
        DormInspectionResultReplaceRequest nullItemsRequest = new DormInspectionResultReplaceRequest();
        nullItemsRequest.setCompanyId(1L);
        nullItemsRequest.setInspectionId(8101L);
        nullItemsRequest.setItems(null);
        assertEquals(0, service.replace(nullItemsRequest, "k3"));
        verify(resultMapper, never()).insert(any(DormInspectionResult.class));

        clearInvocations(resultMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(5L);
        when(resultMapper.selectCount(any())).thenReturn(2L);
        assertEquals(2, service.replace(request, "k"));
        verify(resultMapper, never()).delete(any());
        verify(resultMapper, never()).insert(any(DormInspectionResult.class));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(),
                any(), any(), any());
    }

    @Test
    void pageAndDetail_companyIsolationAndVoFormatting() {
        ServiceException pageNull = assertThrows(ServiceException.class, () -> service.page(null));
        assertEquals("查询条件不能为空", pageNull.getMessage());
        DormInspectionResultQuery noCompany = new DormInspectionResultQuery();
        ServiceException pageNoCompany = assertThrows(ServiceException.class, () -> service.page(noCompany));
        assertEquals("缺少公司ID", pageNoCompany.getMessage());
        DormInspectionResultQuery noInspection = new DormInspectionResultQuery();
        noInspection.setCompanyId(1L);
        ServiceException pageNoInspection = assertThrows(ServiceException.class,
                () -> service.page(noInspection));
        assertEquals("检查记录ID不能为空", pageNoInspection.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 2L, 7101L, "DRAFT"));
        DormInspectionResultQuery crossQuery = new DormInspectionResultQuery();
        crossQuery.setCompanyId(1L);
        crossQuery.setInspectionId(8101L);
        ServiceException pageCross = assertThrows(ServiceException.class, () -> service.page(crossQuery));
        assertEquals("检查记录不存在或无权访问", pageCross.getMessage());
        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, 7101L, "DRAFT"));

        DormInspectionResultQuery badFlag = new DormInspectionResultQuery();
        badFlag.setCompanyId(1L);
        badFlag.setInspectionId(8101L);
        badFlag.setRectificationRequired(2);
        ServiceException badFlagEx = assertThrows(ServiceException.class, () -> service.page(badFlag));
        assertEquals("是否需整改只能为 0 或 1", badFlagEx.getMessage());

        DormInspectionResultQuery badValue = new DormInspectionResultQuery();
        badValue.setCompanyId(1L);
        badValue.setInspectionId(8101L);
        badValue.setResultValue("bad");
        ServiceException badValueEx = assertThrows(ServiceException.class, () -> service.page(badValue));
        assertEquals("检查结果不正确：BAD", badValueEx.getMessage());

        when(resultMapper.selectPage(any(), any())).thenReturn(null);
        DormInspectionResultQuery emptyQuery = new DormInspectionResultQuery();
        emptyQuery.setCompanyId(1L);
        emptyQuery.setInspectionId(8101L);
        assertEquals(0, service.page(emptyQuery).getTotal());

        DormInspectionResult row = result(6201L, 8101L, 7201L, "地面卫生", "PASS",
                new BigDecimal("9.50"), null, 0);
        Page<DormInspectionResult> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(row));
        when(resultMapper.selectPage(any(), any())).thenReturn(page);
        DormInspectionResultQuery query = new DormInspectionResultQuery();
        query.setCompanyId(1L);
        query.setInspectionId(8101L);
        query.setResultValue("pass");
        query.setRectificationRequired(0);
        query.setKeyword("地面");
        var result = service.page(query);
        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        DormInspectionResultVO pageVo = result.getRecords().get(0);
        assertEquals("6201", pageVo.getId());
        assertEquals("8101", pageVo.getInspectionId());
        assertEquals("7201", pageVo.getInspectionItemId());
        assertEquals("9.50", pageVo.getScore());
        verify(resultMapper, times(2)).selectPage(any(), any());

        ServiceException detailNoCompany = assertThrows(ServiceException.class,
                () -> service.detail(null, 6201L));
        assertEquals("缺少公司ID", detailNoCompany.getMessage());
        ServiceException detailNoId = assertThrows(ServiceException.class, () -> service.detail(1L, null));
        assertEquals("检查结果明细ID不能为空", detailNoId.getMessage());
        when(resultMapper.selectById(6201L)).thenReturn(null);
        ServiceException detailMissing = assertThrows(ServiceException.class,
                () -> service.detail(1L, 6201L));
        assertEquals("检查结果明细不存在或无权访问", detailMissing.getMessage());

        when(resultMapper.selectById(6201L)).thenReturn(row);
        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 2L, 7101L, "DRAFT"));
        ServiceException detailCross = assertThrows(ServiceException.class,
                () -> service.detail(1L, 6201L));
        assertEquals("检查结果明细不存在或无权访问", detailCross.getMessage());

        when(inspectionMapper.selectById(8101L)).thenReturn(inspection(8101L, 1L, 7101L, "DRAFT"));
        DormInspectionResultVO vo = service.detail(1L, 6201L);
        assertEquals("6201", vo.getId());
        assertEquals("8101", vo.getInspectionId());
        assertEquals("7201", vo.getInspectionItemId());
        assertEquals("地面卫生", vo.getItemNameSnapshot());
        assertEquals("PASS", vo.getResultValue());
        assertEquals("9.50", vo.getScore());
        assertNull(vo.getFindingDescription());
        assertEquals(0, vo.getRectificationRequired());
        assertEquals("2026-07-01 10:00:00", vo.getCreatedAt());
    }
}
