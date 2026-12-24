package com.bory.gad.affair.inspection;

import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.Affair2BGuardTestBase;
import com.bory.gad.affair.Affair2BTestSupport;
import com.bory.gad.affair.history.constants.AffairHistoryConstants;
import com.bory.gad.affair.history.service.IAffairHistoryService;
import com.bory.gad.affair.inspection.constants.InspectionConstants;
import com.bory.gad.affair.inspection.domain.AffairInspectionItem;
import com.bory.gad.affair.inspection.domain.AffairInspectionPlan;
import com.bory.gad.affair.inspection.domain.InspectionRecord;
import com.bory.gad.affair.inspection.domain.InspectionRectification;
import com.bory.gad.affair.inspection.domain.AffairInspectionResult;
import com.bory.gad.affair.inspection.dto.InspectionRecordActionRequest;
import com.bory.gad.affair.inspection.dto.InspectionRecordUpsertRequest;
import com.bory.gad.affair.inspection.dto.InspectionResultInput;
import com.bory.gad.affair.inspection.mapper.InspectionRecordMapper;
import com.bory.gad.affair.inspection.service.impl.InspectionRecordServiceImpl;
import com.bory.gad.affair.inspection.service.impl.InspectionTxService;
import com.bory.gad.affair.inspection.vo.InspectionRecordDetailVO;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 巡检记录：编号与汇总规则、结果明细校验、提交完成必检项校验与自动生成整改记录、
 * 复核不得为巡检人本人、取消守卫（已复核不可取消）以及业务历史留痕。
 */
class InspectionRecordGuardTest extends Affair2BGuardTestBase {

    private InspectionTxService txService;

    private InspectionRecordMapper recordMapper;

    private IdempotencyGuard idempotencyGuard;

    private BusinessNumberGenerator numberGenerator;

    private IAffairHistoryService historyService;

    private ObjectMapper objectMapper;

    private InspectionRecordServiceImpl service;

    @BeforeAll
    static void initTables() {
        Affair2BTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() throws Exception {
        txService = mock(InspectionTxService.class);
        recordMapper = mock(InspectionRecordMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        historyService = mock(IAffairHistoryService.class);
        objectMapper = mock(ObjectMapper.class);
        service = new InspectionRecordServiceImpl(txService, recordMapper, idempotencyGuard, numberGenerator, historyService, objectMapper);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(InspectionConstants.NUMBER_RECORD, null)).thenReturn("GAD-IR-000001");
        when(numberGenerator.next(InspectionConstants.NUMBER_RECTIFICATION, null)).thenReturn("GAD-RC-000001");
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"snapshot\":true}");
    }

    private InspectionResultInput resultInput(String status, String itemName) {
        InspectionResultInput input = new InspectionResultInput();
        input.setItemNameSnapshot(itemName);
        input.setResultStatus(status);
        return input;
    }

    private InspectionRecordUpsertRequest createRequest(InspectionResultInput... inputs) {
        InspectionRecordUpsertRequest request = new InspectionRecordUpsertRequest();
        request.setInspectionType("safety");
        request.setLocationSnapshot("A区一楼");
        request.setResults(new ArrayList<>(Arrays.asList(inputs)));
        return request;
    }

    private InspectionRecord record(long id, String status, Long inspectorId, Long confirmedBy) {
        InspectionRecord record = new InspectionRecord();
        record.setId(id);
        record.setInspectionNo("GAD-IR-000001");
        record.setInspectionType(InspectionConstants.TYPE_SAFETY);
        record.setInspectorId(inspectorId);
        record.setInspectorName("user-" + inspectorId);
        record.setRecordStatus(status);
        record.setConfirmedBy(confirmedBy);
        return record;
    }

    private AffairInspectionPlan plan(long id, String status) {
        AffairInspectionPlan plan = new AffairInspectionPlan();
        plan.setId(id);
        plan.setPlanCode("PLAN-001");
        plan.setPlanName("安全巡检");
        plan.setInspectionType(InspectionConstants.TYPE_SAFETY);
        plan.setPlanStatus(status);
        plan.setResponsibleDepartmentId(70L);
        plan.setResponsibleEmployeeId(80L);
        return plan;
    }

    private AffairInspectionItem item(long id, String name, int requiredFlag, String status) {
        AffairInspectionItem item = new AffairInspectionItem();
        item.setId(id);
        item.setPlanId(60L);
        item.setItemCode("ITEM-" + id);
        item.setItemName(name);
        item.setRequiredFlag(requiredFlag);
        item.setStatus(status);
        return item;
    }

    private AffairInspectionResult result(long id, Long itemId, String itemName, String status, String problem, Integer rectificationRequired) {
        AffairInspectionResult result = new AffairInspectionResult();
        result.setId(id);
        result.setInspectionItemId(itemId);
        result.setItemNameSnapshot(itemName);
        result.setResultStatus(status);
        result.setProblemDescription(problem);
        result.setRectificationRequired(rectificationRequired);
        return result;
    }

    private InspectionRecordActionRequest action(String reason) {
        InspectionRecordActionRequest request = new InspectionRecordActionRequest();
        request.setReason(reason);
        return request;
    }

    @Test
    void create_generatesInspectionNoAndSummarizesConditional() {
        when(txService.createRecord(any(InspectionRecord.class), anyList(), eq(operator), eq("k"), anyString())).thenReturn(50L);
        String result = service.create(createRequest(resultInput("PASS", "消防通道"), resultInput("NOT_APPLICABLE", "配电室")), "k");
        assertEquals("50", result);
        ArgumentCaptor<InspectionRecord> recordCaptor = ArgumentCaptor.forClass(InspectionRecord.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AffairInspectionResult>> resultsCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).createRecord(recordCaptor.capture(), resultsCaptor.capture(), eq(operator), eq("k"), anyString());
        InspectionRecord saved = recordCaptor.getValue();
        assertEquals(InspectionConstants.RECORD_STATUS_DRAFT, saved.getRecordStatus());
        assertEquals("GAD-IR-000001", saved.getInspectionNo());
        assertEquals(2L, saved.getInspectorId());
        assertEquals("user-2", saved.getInspectorName());
        assertEquals(InspectionConstants.INSPECTION_RESULT_CONDITIONAL, saved.getInspectionResult());
        assertEquals(0, saved.getProblemCount());
        assertEquals(InspectionConstants.TYPE_SAFETY, saved.getInspectionType());
        assertNotNull(saved.getInspectionAt());
        assertEquals(2, resultsCaptor.getValue().size());
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_INSPECTION), eq(50L), eq(AffairHistoryConstants.CHANGE_CREATE), isNull(), anyString(), isNull(), eq(2L));
    }

    @Test
    void create_summarizesFailAndCountsProblems() {
        when(txService.createRecord(any(InspectionRecord.class), anyList(), eq(operator), eq("k"), anyString())).thenReturn(51L);
        InspectionResultInput fail = resultInput("FAIL", "消防通道");
        fail.setProblemDescription("通道被货物占用");
        service.create(createRequest(fail, resultInput("PASS", "配电室")), "k");
        ArgumentCaptor<InspectionRecord> captor = ArgumentCaptor.forClass(InspectionRecord.class);
        verify(txService).createRecord(captor.capture(), anyList(), eq(operator), eq("k"), anyString());
        assertEquals(InspectionConstants.INSPECTION_RESULT_FAIL, captor.getValue().getInspectionResult());
        assertEquals(1, captor.getValue().getProblemCount());
    }

    @Test
    void create_validatesResults() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));
        InspectionRecordUpsertRequest badType = createRequest(resultInput("PASS", "消防通道"));
        badType.setInspectionType("FIRE");
        ServiceException exType = assertThrows(ServiceException.class, () -> service.create(badType, "k"));
        assertTrue(exType.getMessage().contains("巡检类型不正确"));
        InspectionRecordUpsertRequest nullResult = new InspectionRecordUpsertRequest();
        nullResult.setInspectionType("safety");
        nullResult.setResults(new ArrayList<>(Collections.singletonList(null)));
        ServiceException exNullResult = assertThrows(ServiceException.class, () -> service.create(nullResult, "k"));
        assertTrue(exNullResult.getMessage().contains("检查结果明细不能为空"));
        ServiceException exBlankStatus = assertThrows(ServiceException.class, () -> service.create(createRequest(resultInput(" ", "消防通道")), "k"));
        assertTrue(exBlankStatus.getMessage().contains("检查结果状态不能为空"));
        ServiceException exBadStatus = assertThrows(ServiceException.class, () -> service.create(createRequest(resultInput("UNKNOWN", "消防通道")), "k"));
        assertTrue(exBadStatus.getMessage().contains("检查结果状态不正确，仅支持 PASS/FAIL/NOT_APPLICABLE"));
        ServiceException exFailProblem = assertThrows(ServiceException.class, () -> service.create(createRequest(resultInput("FAIL", "消防通道")), "k"));
        assertTrue(exFailProblem.getMessage().contains("不合格项必须填写问题描述"));
        InspectionResultInput passWithRectification = resultInput("PASS", "消防通道");
        passWithRectification.setRectificationRequired(1);
        ServiceException exRectify = assertThrows(ServiceException.class, () -> service.create(createRequest(passWithRectification), "k"));
        assertTrue(exRectify.getMessage().contains("仅不合格项可要求整改"));
        InspectionResultInput badFlag = resultInput("PASS", "消防通道");
        badFlag.setRectificationRequired(2);
        ServiceException exFlag = assertThrows(ServiceException.class, () -> service.create(createRequest(badFlag), "k"));
        assertTrue(exFlag.getMessage().contains("是否需要整改只能为 0 或 1"));
        InspectionResultInput noName = resultInput("PASS", " ");
        ServiceException exName = assertThrows(ServiceException.class, () -> service.create(createRequest(noName), "k"));
        assertTrue(exName.getMessage().contains("项目名称不能为空"));
        InspectionResultInput longRange = resultInput("PASS", "消防通道");
        longRange.setValueRange("A".repeat(256));
        ServiceException exRange = assertThrows(ServiceException.class, () -> service.create(createRequest(longRange), "k"));
        assertTrue(exRange.getMessage().contains("值区间超长，最多 255 字符"));
        InspectionResultInput longObtained = resultInput("PASS", "消防通道");
        longObtained.setObtainedValue("A".repeat(501));
        ServiceException exObtained = assertThrows(ServiceException.class, () -> service.create(createRequest(longObtained), "k"));
        assertTrue(exObtained.getMessage().contains("获取值超长，最多 500 字符"));
        InspectionResultInput longActual = resultInput("PASS", "消防通道");
        longActual.setActualValue("A".repeat(501));
        ServiceException exActual = assertThrows(ServiceException.class, () -> service.create(createRequest(longActual), "k"));
        assertTrue(exActual.getMessage().contains("实际值超长，最多 500 字符"));
        InspectionResultInput itemWithoutPlan = resultInput("PASS", null);
        itemWithoutPlan.setInspectionItemId(5L);
        ServiceException exItemPlan = assertThrows(ServiceException.class, () -> service.create(createRequest(itemWithoutPlan), "k"));
        assertTrue(exItemPlan.getMessage().contains("未关联巡检计划，不能指定检查项目"));
        verify(txService, never()).createRecord(any(), any(), any(), any(), any());
    }

    @Test
    void create_rejectsClosedOrMissingPlan() {
        InspectionRecordUpsertRequest request = createRequest(resultInput("PASS", "消防通道"));
        request.setPlanId(60L);
        when(txService.selectPlanInCompany(60L)).thenReturn(plan(60L, InspectionConstants.PLAN_STATUS_CLOSED));
        ServiceException exClosed = assertThrows(ServiceException.class, () -> service.create(request, "k"));
        assertTrue(exClosed.getMessage().contains("巡检计划已关闭，不能创建巡检记录"));
        when(txService.selectPlanInCompany(60L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.create(request, "k"));
        assertTrue(exMissing.getMessage().contains("巡检计划不存在或无权访问"));
        verify(txService, never()).createRecord(any(), any(), any(), any(), any());
    }

    @Test
    void create_mapsPlanItemsFromPlan() {
        InspectionRecordUpsertRequest request = createRequest();
        request.setPlanId(60L);
        InspectionResultInput input = resultInput("PASS", null);
        input.setInspectionItemId(5L);
        input.setValueRange("0-50");
        input.setObtainedValue(" 75.2 ");
        input.setActualValue(" 76 ");
        request.getResults().add(input);
        when(txService.selectPlanInCompany(60L)).thenReturn(plan(60L, InspectionConstants.PLAN_STATUS_ACTIVE));
        when(txService.listItems(60L)).thenReturn(Collections.emptyList());
        ServiceException exUnknownItem = assertThrows(ServiceException.class, () -> service.create(request, "k"));
        assertTrue(exUnknownItem.getMessage().contains("巡检项目不存在或不属于关联的巡检计划"));
        AffairInspectionItem planItem = item(5L, "消防通道", 1, "ACTIVE");
        planItem.setValueRange("0-100");
        when(txService.listItems(60L)).thenReturn(Collections.singletonList(planItem));
        when(txService.createRecord(any(InspectionRecord.class), anyList(), eq(operator), eq("k"), anyString())).thenReturn(52L);
        assertEquals("52", service.create(request, "k"));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AffairInspectionResult>> resultsCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).createRecord(any(InspectionRecord.class), resultsCaptor.capture(), eq(operator), eq("k"), anyString());
        AffairInspectionResult saved = resultsCaptor.getValue().get(0);
        assertEquals("消防通道", saved.getItemNameSnapshot());
        assertEquals(5L, saved.getInspectionItemId());
        assertEquals("0-100", saved.getValueRange());
        assertEquals("75.2", saved.getObtainedValue());
        assertEquals("76", saved.getActualValue());
    }

    @Test
    void create_trimsResultValueFieldsAndMapsDetailVo() throws Exception {
        InspectionResultInput input = resultInput("PASS", "消防通道");
        input.setValueRange(" 0-100 ");
        input.setObtainedValue(" 72.5 ");
        input.setActualValue(" 73 ");
        when(txService.createRecord(any(InspectionRecord.class), anyList(), eq(operator), eq("k"), anyString())).thenReturn(53L);
        assertEquals("53", service.create(createRequest(input), "k"));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AffairInspectionResult>> resultsCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).createRecord(any(InspectionRecord.class), resultsCaptor.capture(), eq(operator), eq("k"), anyString());
        AffairInspectionResult saved = resultsCaptor.getValue().get(0);
        assertEquals("0-100", saved.getValueRange());
        assertEquals("72.5", saved.getObtainedValue());
        assertEquals("73", saved.getActualValue());
        AffairInspectionResult detailResult = result(601L, null, "消防通道", "PASS", null, 0);
        detailResult.setValueRange("0-100");
        detailResult.setObtainedValue("72.5");
        detailResult.setActualValue("73");
        when(txService.selectRecordInCompany(50L)).thenReturn(record(50L, InspectionConstants.RECORD_STATUS_DRAFT, 2L, null));
        when(txService.listResults(50L)).thenReturn(Collections.singletonList(detailResult));
        InspectionRecordDetailVO detail = service.detail(50L);
        assertEquals(1, detail.getResults().size());
        assertEquals("0-100", detail.getResults().get(0).getValueRange());
        assertEquals("72.5", detail.getResults().get(0).getObtainedValue());
        assertEquals("73", detail.getResults().get(0).getActualValue());
    }

    @Test
    void update_onlyDraftAllowedAndSucceedsForDraft() throws Exception {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.update(50L, null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));
        InspectionRecordUpsertRequest request = createRequest(resultInput("PASS", "消防通道"));
        ServiceException exId = assertThrows(ServiceException.class, () -> service.update(null, request, "k"));
        assertTrue(exId.getMessage().contains("巡检记录ID不能为空"));
        when(txService.selectRecordInCompany(50L)).thenReturn(record(50L, InspectionConstants.RECORD_STATUS_COMPLETED, 9L, null));
        ServiceException exStatus = assertThrows(ServiceException.class, () -> service.update(50L, request, "k"));
        assertTrue(exStatus.getMessage().contains("仅草稿巡检记录可修改，当前状态：COMPLETED"));
        verify(txService, never()).updateRecord(any(), any(), any(), any(), any(), any());
        InspectionRecord draft = record(51L, InspectionConstants.RECORD_STATUS_DRAFT, 9L, null);
        when(txService.selectRecordInCompany(51L)).thenReturn(draft);
        service.update(51L, request, "k");
        verify(txService).updateRecord(eq(draft), any(InspectionRecord.class), anyList(), eq(operator), eq("k"), anyString());
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_INSPECTION), eq(51L), eq(AffairHistoryConstants.CHANGE_UPDATE), anyString(), anyString(), isNull(), eq(2L));
    }

    @Test
    void complete_rejectsNonDraftAndEmptyResults() {
        when(txService.selectRecordInCompany(50L)).thenReturn(record(50L, InspectionConstants.RECORD_STATUS_COMPLETED, 9L, null));
        ServiceException exStatus = assertThrows(ServiceException.class, () -> service.complete(50L, "k"));
        assertTrue(exStatus.getMessage().contains("仅草稿巡检记录可提交完成，当前状态：COMPLETED"));
        when(txService.selectRecordInCompany(51L)).thenReturn(record(51L, InspectionConstants.RECORD_STATUS_DRAFT, 9L, null));
        when(txService.listResults(51L)).thenReturn(Collections.emptyList());
        ServiceException exEmpty = assertThrows(ServiceException.class, () -> service.complete(51L, "k"));
        assertTrue(exEmpty.getMessage().contains("巡检记录至少需要一条检查结果"));
        when(txService.listResults(52L)).thenReturn(null);
        when(txService.selectRecordInCompany(52L)).thenReturn(record(52L, InspectionConstants.RECORD_STATUS_DRAFT, 9L, null));
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.complete(52L, "k"));
        assertTrue(exNull.getMessage().contains("巡检记录至少需要一条检查结果"));
        verify(txService, never()).completeRecord(any(), any(), any(), any(), any(), any());
    }

    @Test
    void complete_validatesResultDetails() {
        when(txService.selectRecordInCompany(50L)).thenReturn(record(50L, InspectionConstants.RECORD_STATUS_DRAFT, 9L, null));
        when(txService.listResults(50L)).thenReturn(Collections.singletonList(result(501L, null, "消防通道", "UNKNOWN", null, 0)));
        ServiceException exStatus = assertThrows(ServiceException.class, () -> service.complete(50L, "k"));
        assertTrue(exStatus.getMessage().contains("检查结果状态不正确，仅支持 PASS/FAIL/NOT_APPLICABLE"));
        when(txService.listResults(50L)).thenReturn(Collections.singletonList(result(501L, null, "消防通道", "FAIL", null, 0)));
        ServiceException exProblem = assertThrows(ServiceException.class, () -> service.complete(50L, "k"));
        assertTrue(exProblem.getMessage().contains("不合格项必须填写问题描述"));
        when(txService.listResults(50L)).thenReturn(Collections.singletonList(result(501L, null, "消防通道", "PASS", null, 1)));
        ServiceException exRectify = assertThrows(ServiceException.class, () -> service.complete(50L, "k"));
        assertTrue(exRectify.getMessage().contains("仅不合格项可要求整改"));
        when(txService.listResults(50L)).thenReturn(Collections.singletonList(result(501L, null, "消防通道", "PASS", null, 2)));
        ServiceException exFlag = assertThrows(ServiceException.class, () -> service.complete(50L, "k"));
        assertTrue(exFlag.getMessage().contains("是否需要整改只能为 0 或 1"));
        verify(txService, never()).completeRecord(any(), any(), any(), any(), any(), any());
    }

    @Test
    void complete_checksRequiredPlanItems() {
        InspectionRecord draft = record(50L, InspectionConstants.RECORD_STATUS_DRAFT, 9L, null);
        draft.setPlanId(60L);
        when(txService.selectRecordInCompany(50L)).thenReturn(draft);
        when(txService.listResults(50L)).thenReturn(Collections.singletonList(result(501L, 5L, "消防通道", "PASS", null, 0)));
        when(txService.selectPlanInCompany(60L)).thenReturn(plan(60L, InspectionConstants.PLAN_STATUS_ACTIVE));
        when(txService.listItems(60L)).thenReturn(Arrays.asList(item(5L, "消防通道", 1, InspectionConstants.ITEM_STATUS_ACTIVE), item(6L, "灭火器配置", 1, InspectionConstants.ITEM_STATUS_ACTIVE), item(7L, "选检项", 0, InspectionConstants.ITEM_STATUS_ACTIVE), item(8L, "已停用项", 1, InspectionConstants.ITEM_STATUS_INACTIVE)));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.complete(50L, "k"));
        assertTrue(ex.getMessage().contains("缺少必检项目：灭火器配置"));
        verify(txService, never()).completeRecord(any(), any(), any(), any(), any(), any());
    }

    @Test
    void complete_createsRectificationsAndTransitionsRecord() {
        InspectionRecord draft = record(50L, InspectionConstants.RECORD_STATUS_DRAFT, 9L, null);
        draft.setPlanId(60L);
        when(txService.selectRecordInCompany(50L)).thenReturn(draft);
        when(txService.listResults(50L)).thenReturn(Arrays.asList(result(501L, 5L, "消防通道", "FAIL", "通道被货物占用", 1), result(502L, 6L, "灭火器配置", "PASS", null, 0)));
        when(txService.selectPlanInCompany(60L)).thenReturn(plan(60L, InspectionConstants.PLAN_STATUS_ACTIVE));
        when(txService.listItems(60L)).thenReturn(Arrays.asList(item(5L, "消防通道", 1, InspectionConstants.ITEM_STATUS_ACTIVE), item(6L, "灭火器配置", 1, InspectionConstants.ITEM_STATUS_ACTIVE)));
        service.complete(50L, "k");
        ArgumentCaptor<InspectionRecord> patchCaptor = ArgumentCaptor.forClass(InspectionRecord.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<InspectionRectification>> rectCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).completeRecord(eq(draft), patchCaptor.capture(), rectCaptor.capture(), eq(operator), eq("k"), anyString());
        InspectionRecord patch = patchCaptor.getValue();
        assertEquals(InspectionConstants.RECORD_STATUS_COMPLETED, patch.getRecordStatus());
        assertEquals(InspectionConstants.INSPECTION_RESULT_FAIL, patch.getInspectionResult());
        assertEquals(1, patch.getProblemCount());
        List<InspectionRectification> rectifications = rectCaptor.getValue();
        assertEquals(1, rectifications.size());
        InspectionRectification rectification = rectifications.get(0);
        assertEquals("GAD-RC-000001", rectification.getRectificationNo());
        assertEquals(501L, rectification.getInspectionResultId());
        assertEquals("通道被货物占用", rectification.getRectificationDescription());
        assertEquals(70L, rectification.getResponsibleDepartmentId());
        assertEquals(80L, rectification.getResponsibleEmployeeId());
        assertEquals(InspectionConstants.RECTIFICATION_OPEN, rectification.getRectificationStatus());
        assertEquals(2L, rectification.getCreatedBy());
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_INSPECTION), eq(50L), eq(AffairHistoryConstants.CHANGE_SUBMIT), anyString(), anyString(), isNull(), eq(2L));
    }

    @Test
    void confirm_guardsSelfInspectorAndDuplicate() throws Exception {
        when(txService.selectRecordInCompany(50L)).thenReturn(record(50L, InspectionConstants.RECORD_STATUS_DRAFT, 9L, null));
        ServiceException exStatus = assertThrows(ServiceException.class, () -> service.confirm(50L, "k"));
        assertTrue(exStatus.getMessage().contains("仅已完成的巡检记录可复核，当前状态：DRAFT"));
        when(txService.selectRecordInCompany(51L)).thenReturn(record(51L, InspectionConstants.RECORD_STATUS_COMPLETED, 9L, 7L));
        ServiceException exConfirmed = assertThrows(ServiceException.class, () -> service.confirm(51L, "k"));
        assertTrue(exConfirmed.getMessage().contains("巡检记录已复核，请勿重复复核"));
        when(txService.selectRecordInCompany(52L)).thenReturn(record(52L, InspectionConstants.RECORD_STATUS_COMPLETED, 2L, null));
        ServiceException exSelf = assertThrows(ServiceException.class, () -> service.confirm(52L, "k"));
        assertTrue(exSelf.getMessage().contains("复核人不能是巡检人本人，请交由他人复核"));
        verify(txService, never()).confirmRecord(any(), any(), any(), any(), any());
        when(txService.selectRecordInCompany(53L)).thenReturn(record(53L, InspectionConstants.RECORD_STATUS_COMPLETED, 9L, null));
        service.confirm(53L, "k");
        ArgumentCaptor<InspectionRecord> captor = ArgumentCaptor.forClass(InspectionRecord.class);
        verify(txService).confirmRecord(eq(53L), captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(2L, captor.getValue().getConfirmedBy());
        assertNotNull(captor.getValue().getConfirmedAt());
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_INSPECTION), eq(53L), eq(AffairHistoryConstants.CHANGE_CONFIRM), anyString(), anyString(), isNull(), eq(2L));
    }

    @Test
    void cancel_guardsConfirmedAndCancelledRecords() {
        ServiceException exReason = assertThrows(ServiceException.class, () -> service.cancel(50L, null, "k"));
        assertTrue(exReason.getMessage().contains("取消原因不能为空"));
        when(txService.selectRecordInCompany(50L)).thenReturn(record(50L, InspectionConstants.RECORD_STATUS_COMPLETED, 9L, 7L));
        ServiceException exConfirmed = assertThrows(ServiceException.class, () -> service.cancel(50L, action("重复"), "k"));
        assertTrue(exConfirmed.getMessage().contains("已复核的巡检记录不可取消"));
        when(txService.selectRecordInCompany(51L)).thenReturn(record(51L, InspectionConstants.RECORD_STATUS_CANCELLED, 9L, null));
        ServiceException exCancelled = assertThrows(ServiceException.class, () -> service.cancel(51L, action("重复"), "k"));
        assertTrue(exCancelled.getMessage().contains("当前状态不可取消，当前状态：CANCELLED"));
        verify(txService, never()).cancelRecord(any(), any(), any(), any(), any(), any(), any());
        when(txService.selectRecordInCompany(52L)).thenReturn(record(52L, InspectionConstants.RECORD_STATUS_DRAFT, 9L, null));
        service.cancel(52L, action("重复登记"), "k");
        ArgumentCaptor<InspectionRecord> patchCaptor = ArgumentCaptor.forClass(InspectionRecord.class);
        verify(txService).cancelRecord(eq(52L), eq(InspectionConstants.RECORD_STATUS_DRAFT), patchCaptor.capture(), eq("重复登记"), eq(operator), eq("k"), anyString());
        assertEquals(InspectionConstants.RECORD_STATUS_CANCELLED, patchCaptor.getValue().getRecordStatus());
        when(txService.selectRecordInCompany(53L)).thenReturn(record(53L, InspectionConstants.RECORD_STATUS_COMPLETED, 9L, null));
        service.cancel(53L, action("误报"), "k");
        verify(txService).cancelRecord(eq(53L), eq(InspectionConstants.RECORD_STATUS_COMPLETED), any(InspectionRecord.class), eq("误报"), eq(operator), eq("k"), anyString());
    }

    @Test
    void companyIsolationAndIdempotentReplay() {
        when(txService.selectRecordInCompany(50L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.complete(50L, "k"));
        assertTrue(exMissing.getMessage().contains("巡检记录不存在或无权访问"));
        ServiceException exId = assertThrows(ServiceException.class, () -> service.complete(null, "k"));
        assertTrue(exId.getMessage().contains("巡检记录ID不能为空"));
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1L);
        service.complete(50L, "k");
        verify(txService, times(1)).selectRecordInCompany(eq(50L));
        verify(txService, never()).completeRecord(any(), any(), any(), any(), any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(9L);
        assertEquals("9", service.create(createRequest(resultInput("PASS", "消防通道")), "k"));
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void historyFailureDoesNotBlockCreate() throws Exception {
        when(objectMapper.writeValueAsString(any())).thenThrow(new RuntimeException("serialize boom"));
        when(txService.createRecord(any(InspectionRecord.class), anyList(), eq(operator), eq("k"), anyString())).thenReturn(55L);
        assertEquals("55", service.create(createRequest(resultInput("PASS", "消防通道")), "k"));
        verify(txService).createRecord(any(InspectionRecord.class), anyList(), eq(operator), eq("k"), anyString());
    }
}
