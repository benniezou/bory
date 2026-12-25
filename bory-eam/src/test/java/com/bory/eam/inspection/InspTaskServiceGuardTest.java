package com.bory.eam.inspection;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.eam.base.EamInspGuardTestBase;
import com.bory.gad.common.support.AuditTrail;
import com.bory.eam.inspection.constants.InspConstants;
import com.bory.eam.inspection.domain.InspResult;
import com.bory.eam.inspection.domain.InspResultFile;
import com.bory.eam.inspection.domain.InspResultHistory;
import com.bory.eam.inspection.domain.InspTask;
import com.bory.eam.inspection.domain.InspTaskItem;
import com.bory.eam.inspection.dto.InspResultInput;
import com.bory.eam.inspection.dto.InspTaskSaveRequest;
import com.bory.eam.inspection.mapper.InspPlanMapper;
import com.bory.eam.inspection.mapper.InspResultFileMapper;
import com.bory.eam.inspection.mapper.InspResultHistoryMapper;
import com.bory.eam.inspection.mapper.InspResultMapper;
import com.bory.eam.inspection.mapper.InspTaskGenerationLogMapper;
import com.bory.eam.inspection.mapper.InspTaskItemMapper;
import com.bory.eam.inspection.mapper.InspTaskMapper;
import com.bory.eam.inspection.mapper.InspTemplateMapper;
import com.bory.eam.inspection.service.InspTaskGenerationService;
import com.bory.eam.inspection.service.InspTaskService;
import com.bory.eam.inspection.support.InspObjectPort;
import com.bory.eam.inspection.support.InspRuleEvaluator;
import com.bory.eam.inspection.support.InspSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class InspTaskServiceGuardTest extends EamInspGuardTestBase {

    private static final Long TASK_ID = 600L;
    private static final Long ITEM_ID = 100L;

    private InspTaskMapper taskMapper;
    private InspTaskItemMapper taskItemMapper;
    private InspResultMapper resultMapper;
    private InspResultHistoryMapper historyMapper;
    private InspResultFileMapper resultFileMapper;
    private InspObjectPort objectPort;
    private AuditTrail auditTrail;
    private InspTaskGenerationService generationService;
    private InspTaskService service;

    @BeforeAll
    static void initTableInfo() {
        InspTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        taskMapper = mock(InspTaskMapper.class);
        taskItemMapper = mock(InspTaskItemMapper.class);
        resultMapper = mock(InspResultMapper.class);
        historyMapper = mock(InspResultHistoryMapper.class);
        resultFileMapper = mock(InspResultFileMapper.class);
        objectPort = mock(InspObjectPort.class);
        auditTrail = mock(AuditTrail.class);
        generationService = mock(InspTaskGenerationService.class);
        InspSupport support = new InspSupport(new ObjectMapper());
        service = new InspTaskService(taskMapper, taskItemMapper, resultMapper, historyMapper,
                resultFileMapper, mock(InspPlanMapper.class), mock(InspTemplateMapper.class), objectPort,
                new InspRuleEvaluator(support), generationService, support, auditTrail);
        when(objectPort.requireUploadFile(any())).thenAnswer(inv -> inv.getArgument(0));
        when(objectPort.resolveFileName(any(), any())).thenAnswer(inv -> "file-" + inv.getArgument(0));
        when(taskMapper.update(isNull(), any())).thenReturn(1);
        when(taskItemMapper.update(isNull(), any())).thenReturn(1);
        when(resultMapper.update(isNull(), any())).thenReturn(1);
    }

    @Test
    void submitRejectsStaleSubmitVersion() {
        InspTask task = task(InspConstants.TASK_IN_PROGRESS, 0);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        InspTaskSaveRequest request = new InspTaskSaveRequest();
        request.setSubmitVersion(1);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submitTask(TASK_ID, request));
        assertEquals("任务提交版本已变化，请刷新后重试", ex.getMessage());
        verify(taskItemMapper, never()).selectList(any());
        verify(taskMapper, never()).update(isNull(), any());
    }

    @Test
    void submitRejectsMissingRequiredItem() {
        InspTask task = task(InspConstants.TASK_IN_PROGRESS, 0);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        when(taskItemMapper.selectList(any())).thenReturn(List.of(item(1, 0)));
        InspTaskSaveRequest request = new InspTaskSaveRequest();
        request.setSubmitVersion(0);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submitTask(TASK_ID, request));
        assertEquals("必填项目未填写结果：消防通道", ex.getMessage());
        verify(taskMapper, never()).update(isNull(), any());
    }

    @Test
    void submitRejectsForeignAndDuplicateResultRows() {
        InspTask task = task(InspConstants.TASK_IN_PROGRESS, 0);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        when(taskItemMapper.selectList(any())).thenReturn(List.of(item(0, 0)));

        InspTaskSaveRequest foreign = new InspTaskSaveRequest();
        foreign.setSubmitVersion(0);
        foreign.setResults(List.of(resultInput(888L)));
        ServiceException foreignEx = assertThrows(ServiceException.class, () -> service.submitTask(TASK_ID, foreign));
        assertEquals("结果行不属于当前任务：888", foreignEx.getMessage());

        InspTaskSaveRequest duplicate = new InspTaskSaveRequest();
        duplicate.setSubmitVersion(0);
        duplicate.setResults(List.of(resultInput(ITEM_ID), resultInput(ITEM_ID)));
        ServiceException dupEx = assertThrows(ServiceException.class, () -> service.submitTask(TASK_ID, duplicate));
        assertEquals("结果行重复：" + ITEM_ID, dupEx.getMessage());
    }

    @Test
    void submitRejectsAbnormalItemWithoutRequiredPhoto() {
        InspTask task = task(InspConstants.TASK_IN_PROGRESS, 0);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        InspTaskItem item = booleanItem(1, 1);
        item.setRuleSnapshot(booleanRule("异常"));
        when(taskItemMapper.selectList(any())).thenReturn(List.of(item));
        InspTaskSaveRequest request = new InspTaskSaveRequest();
        request.setSubmitVersion(0);
        InspResultInput input = resultInput(ITEM_ID);
        input.setResultStatus("PASS");
        input.setValueText("false");
        request.setResults(List.of(input));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submitTask(TASK_ID, request));
        assertEquals("异常项目必须上传照片：消防通道", ex.getMessage());
        verify(resultMapper, never()).insert(any(InspResult.class));
    }

    @Test
    void submitRejectsRequiredNumberWithoutValue() {
        InspTask task = task(InspConstants.TASK_IN_PROGRESS, 0);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        InspTaskItem item = item(1, 0);
        item.setDataTypeSnapshot(InspConstants.DATA_TYPE_NUMBER);
        item.setFieldConfigSnapshot("{\"unit\":\"℃\"}");
        when(taskItemMapper.selectList(any())).thenReturn(List.of(item));
        InspTaskSaveRequest request = new InspTaskSaveRequest();
        request.setSubmitVersion(0);
        InspResultInput input = resultInput(ITEM_ID);
        input.setResultStatus("PASS");
        request.setResults(List.of(input));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submitTask(TASK_ID, request));
        assertEquals("数值型项目必须填写有效数值：消防通道", ex.getMessage());
    }

    @Test
    void submitRejectsNotApplicableStatus() {
        InspTask task = task(InspConstants.TASK_IN_PROGRESS, 0);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        InspTaskItem item = item(0, 0);
        item.setAllowNa(1);
        when(taskItemMapper.selectList(any())).thenReturn(List.of(item));
        InspTaskSaveRequest request = new InspTaskSaveRequest();
        request.setSubmitVersion(0);
        InspResultInput input = resultInput(ITEM_ID);
        input.setResultStatus("NOT_APPLICABLE");
        request.setResults(List.of(input));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submitTask(TASK_ID, request));
        assertEquals("该项目不允许标记不适用：消防通道", ex.getMessage());
    }

    @Test
    void submitCompletesTaskImmediatelyAndWritesNormalizedResult() {
        InspTask task = task(InspConstants.TASK_IN_PROGRESS, 0);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        InspTaskItem item = item(1, 0);
        item.setDataTypeSnapshot(InspConstants.DATA_TYPE_NUMBER);
        item.setFieldConfigSnapshot("{\"unit\":\"℃\",\"precision\":1}");
        item.setRuleSnapshot("[{\"ruleType\":\"NUMBER\",\"ruleExpression\":{\"min\":0,\"max\":100,"
                + "\"minInclusive\":true,\"maxInclusive\":true},\"resultLevel\":\"HIGH\"}]");
        when(taskItemMapper.selectList(any())).thenReturn(List.of(item));
        InspTaskSaveRequest request = new InspTaskSaveRequest();
        request.setSubmitVersion(0);
        InspResultInput input = resultInput(ITEM_ID);
        input.setNumericValue(new BigDecimal("120"));
        input.setAbnormalReason("温度偏高");
        request.setResults(List.of(input));

        service.submitTask(TASK_ID, request);

        ArgumentCaptor<InspResult> captor = ArgumentCaptor.forClass(InspResult.class);
        verify(resultMapper).insert(captor.capture());
        InspResult saved = captor.getValue();
        assertEquals(InspConstants.RESULT_FAIL, saved.getResultStatus());
        assertEquals(1, saved.getIsAbnormal());
        assertEquals(InspConstants.LEVEL_MEDIUM, saved.getAbnormalLevel());
        assertEquals("温度偏高", saved.getAbnormalReason());
        assertEquals("℃", saved.getUnitSnapshot());
        assertEquals(1, saved.getSubmitted());
        verify(auditTrail).logStatus(eq("INSP_TASK"), eq(TASK_ID), eq("BUSINESS"),
                eq(InspConstants.TASK_IN_PROGRESS), eq(InspConstants.TASK_COMPLETED),
                eq("TASK_SUBMIT"), any(), any());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void submitMarksTaskOverdueWhenSubmittedAfterDueAt() {
        InspTask task = task(InspConstants.TASK_IN_PROGRESS, 0);
        task.setDueAt(LocalDateTime.now().minusMinutes(45));
        task.setIsOverdue(0);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        when(taskItemMapper.selectList(any())).thenReturn(List.of());
        when(resultMapper.selectList(any())).thenReturn(List.of());
        when(resultFileMapper.selectList(any())).thenReturn(List.of());
        InspTaskSaveRequest request = new InspTaskSaveRequest();
        request.setSubmitVersion(0);
        request.setResults(List.of());

        service.submitTask(TASK_ID, request);

        ArgumentCaptor<LambdaUpdateWrapper<InspTask>> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(taskMapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper<InspTask> wrapper = captor.getValue();
        assertTrue(wrapper.getSqlSet().contains("is_overdue"));
        assertTrue(wrapper.getSqlSet().contains("overdue_minutes"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(1));
        assertTrue(wrapper.getParamNameValuePairs().values().stream()
                .anyMatch(v -> v instanceof Long l && l >= 45L));
    }

    @Test
    void submitAbnormalWithPhotoAllowsEmptyAbnormalReason() {
        InspTask task = task(InspConstants.TASK_PENDING, 0);
        task.setStartedAt(null);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        InspTaskItem item = booleanItem(1, 1);
        item.setRuleSnapshot(booleanRule("异常"));
        when(taskItemMapper.selectList(any())).thenReturn(List.of(item));
        when(resultFileMapper.insert(any(InspResultFile.class))).thenReturn(1);
        when(resultMapper.insert(any(InspResult.class))).thenAnswer(inv -> {
            ((InspResult) inv.getArgument(0)).setId(901L);
            return 1;
        });

        InspTaskSaveRequest request = new InspTaskSaveRequest();
        request.setSubmitVersion(0);
        InspResultInput input = resultInput(ITEM_ID);
        input.setValueText("false");
        input.setFileIds(List.of(11L));
        request.setResults(List.of(input));

        service.submitTask(TASK_ID, request);

        ArgumentCaptor<InspResult> captor = ArgumentCaptor.forClass(InspResult.class);
        verify(resultMapper).insert(captor.capture());
        InspResult saved = captor.getValue();
        assertEquals(InspConstants.RESULT_FAIL, saved.getResultStatus());
        assertEquals("异常", saved.getValueText());
        assertEquals("false", saved.getValueJson());
        assertNull(saved.getAbnormalReason());
        assertEquals(1, saved.getIsAbnormal());
        ArgumentCaptor<InspResultFile> fileCaptor = ArgumentCaptor.forClass(InspResultFile.class);
        verify(resultFileMapper).insert(fileCaptor.capture());
        assertEquals(11L, fileCaptor.getValue().getFileId());
        assertEquals(901L, fileCaptor.getValue().getResultId());
        verify(auditTrail).logStatus(eq("INSP_TASK"), eq(TASK_ID), eq("BUSINESS"),
                eq(InspConstants.TASK_PENDING), eq(InspConstants.TASK_COMPLETED),
                eq("TASK_SUBMIT"), any(), any());
    }

    @Test
    void draftOnlyValidatesFormatAndAllowsMissingRequiredAndAbnormalPhoto() {
        InspTask task = task(InspConstants.TASK_IN_PROGRESS, 0);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        InspTaskItem requiredItem = booleanItem(1, 1);
        requiredItem.setRuleSnapshot(booleanRule("异常"));
        InspTaskItem second = item(1, 0);
        second.setId(101L);
        second.setItemId(501L);
        second.setItemNameSnapshot("备注项");
        second.setDataTypeSnapshot(InspConstants.DATA_TYPE_TEXT);
        when(taskItemMapper.selectList(any())).thenReturn(List.of(requiredItem, second));

        InspTaskSaveRequest request = new InspTaskSaveRequest();
        request.setSubmitVersion(0);
        InspResultInput input = resultInput(ITEM_ID);
        input.setValueText("false");
        request.setResults(List.of(input));

        service.saveDraft(TASK_ID, request);

        ArgumentCaptor<InspResult> captor = ArgumentCaptor.forClass(InspResult.class);
        verify(resultMapper).insert(captor.capture());
        InspResult saved = captor.getValue();
        assertEquals(InspConstants.RESULT_FAIL, saved.getResultStatus());
        assertEquals(0, saved.getSubmitted());
        verify(taskMapper).update(isNull(), any());
    }

    @Test
    void draftRejectsInvalidNumberFormatAndOversizedText() {
        InspTask task = task(InspConstants.TASK_IN_PROGRESS, 0);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        InspTaskItem numberItem = item(0, 0);
        numberItem.setDataTypeSnapshot(InspConstants.DATA_TYPE_NUMBER);
        when(taskItemMapper.selectList(any())).thenReturn(List.of(numberItem));
        InspTaskSaveRequest numberReq = new InspTaskSaveRequest();
        numberReq.setSubmitVersion(0);
        InspResultInput badNumber = resultInput(ITEM_ID);
        badNumber.setValueText("abc");
        numberReq.setResults(List.of(badNumber));
        ServiceException numEx = assertThrows(ServiceException.class, () -> service.saveDraft(TASK_ID, numberReq));
        assertEquals("数值型项目必须填写有效数值：消防通道", numEx.getMessage());

        InspTaskItem textItem = item(0, 0);
        textItem.setDataTypeSnapshot(InspConstants.DATA_TYPE_TEXT);
        textItem.setFieldConfigSnapshot("{\"maxLength\":5}");
        when(taskItemMapper.selectList(any())).thenReturn(List.of(textItem));
        InspTaskSaveRequest textReq = new InspTaskSaveRequest();
        textReq.setSubmitVersion(0);
        InspResultInput longText = resultInput(ITEM_ID);
        longText.setValueText("123456");
        textReq.setResults(List.of(longText));
        ServiceException textEx = assertThrows(ServiceException.class, () -> service.saveDraft(TASK_ID, textReq));
        assertEquals("文本长度不能超过 5 字：消防通道", textEx.getMessage());
    }

    @Test
    void draftUpdateWritesResultHistory() {
        InspTask task = task(InspConstants.TASK_IN_PROGRESS, 0);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        InspTaskItem item = item(1, 0);
        when(taskItemMapper.selectList(any())).thenReturn(List.of(item));
        InspResult existing = new InspResult();
        existing.setId(800L);
        existing.setTaskId(TASK_ID);
        existing.setTaskItemId(ITEM_ID);
        existing.setResultStatus(InspConstants.RESULT_FAIL);
        existing.setIsAbnormal(1);
        existing.setResultVersion(1);
        existing.setSubmitted(0);
        when(resultMapper.selectList(any())).thenReturn(List.of(existing));
        when(historyMapper.insert(any(InspResultHistory.class))).thenReturn(1);

        InspTaskSaveRequest request = new InspTaskSaveRequest();
        request.setSubmitVersion(0);
        InspResultInput input = resultInput(ITEM_ID);
        input.setValueText("true");
        request.setResults(List.of(input));

        service.saveDraft(TASK_ID, request);

        verify(historyMapper).insert(any(InspResultHistory.class));
        verify(resultMapper).update(isNull(), any());
    }

    @Test
    void draftOptionalBlankInputClearsExistingResult() {
        InspTask task = task(InspConstants.TASK_IN_PROGRESS, 0);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        InspTaskItem item = item(0, 0);
        when(taskItemMapper.selectList(any())).thenReturn(List.of(item));
        InspResult existing = new InspResult();
        existing.setId(801L);
        existing.setTaskId(TASK_ID);
        existing.setTaskItemId(ITEM_ID);
        existing.setResultVersion(1);
        when(resultMapper.selectList(any())).thenReturn(List.of(existing));

        InspTaskSaveRequest request = new InspTaskSaveRequest();
        request.setSubmitVersion(0);
        request.setResults(List.of(resultInput(ITEM_ID)));

        service.saveDraft(TASK_ID, request);

        verify(resultMapper).deleteById(801L);
    }

    @Test
    void submitRejectsAssigneeMismatchIncludingNullAssignee() {
        InspTask task = task(InspConstants.TASK_IN_PROGRESS, 0);
        task.setAssigneeId(99L);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        InspTaskSaveRequest request = new InspTaskSaveRequest();
        request.setSubmitVersion(0);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.submitTask(TASK_ID, request));
        assertEquals("仅指定执行人可填写任务结果", ex.getMessage());

        task.setAssigneeId(null);
        ServiceException nullEx = assertThrows(ServiceException.class, () -> service.submitTask(TASK_ID, request));
        assertEquals("仅指定执行人可填写任务结果", nullEx.getMessage());
    }

    @Test
    void startTaskEnforcesAssigneeAndCas() {
        InspTask task = task(InspConstants.TASK_PENDING, 0);
        task.setAssigneeId(88L);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        ServiceException mismatch = assertThrows(ServiceException.class, () -> service.startTask(TASK_ID));
        assertEquals("仅指定执行人可开始执行该任务", mismatch.getMessage());

        task.setAssigneeId(2L);
        when(taskMapper.update(isNull(), any())).thenReturn(0);
        ServiceException cas = assertThrows(ServiceException.class, () -> service.startTask(TASK_ID));
        assertEquals("任务状态已变化，请刷新后重试", cas.getMessage());
        verifyNoInteractions(auditTrail);
    }

    @Test
    void taskDetailAutoStartsOnlyForAssignee() {
        InspTask task = task(InspConstants.TASK_PENDING, 0);
        task.setAssigneeId(2L);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        when(taskItemMapper.selectList(any())).thenReturn(List.of());
        when(resultMapper.selectList(any())).thenReturn(List.of());
        when(resultFileMapper.selectList(any())).thenReturn(List.of());

        Map<String, Object> detail = service.taskDetail(TASK_ID);

        assertEquals(Boolean.TRUE, detail.get("editable"));
        verify(taskMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq("INSP_TASK"), eq(TASK_ID), eq("BUSINESS"),
                eq(InspConstants.TASK_PENDING), eq(InspConstants.TASK_IN_PROGRESS),
                eq("TASK_START"), any(), isNull());
    }

    @Test
    void refreshOverdueMarksKeepOpenAndCancelsOnOverdue() {
        InspTask keep = task(InspConstants.TASK_PENDING, 0);
        keep.setId(601L);
        keep.setDueAt(LocalDateTime.now().minusMinutes(15));
        keep.setIsOverdue(0);
        keep.setTaskSnapshot("{\"overduePolicy\":\"KEEP_OPEN\"}");
        InspTask cancel = task(InspConstants.TASK_IN_PROGRESS, 0);
        cancel.setId(602L);
        cancel.setDueAt(LocalDateTime.now().minusMinutes(30));
        cancel.setIsOverdue(0);
        cancel.setTaskSnapshot("{\"overduePolicy\":\"CANCEL_ON_OVERDUE\"}");
        when(taskMapper.selectList(any())).thenReturn(List.of(keep, cancel));

        int count = service.refreshOverdue();

        assertEquals(2, count);
        verify(taskMapper, org.mockito.Mockito.times(2)).update(isNull(), any());
        verify(auditTrail).logStatus(eq("INSP_TASK"), eq(602L), eq("BUSINESS"),
                eq(InspConstants.TASK_IN_PROGRESS), eq(InspConstants.TASK_CANCELLED),
                eq("TASK_OVERDUE_CANCEL"), any(), eq("逾期自动取消"));
    }

    @Test
    void recordDetailRejectsUnfinishedTaskAndPageRejectsBadResultFilter() {
        InspTask task = task(InspConstants.TASK_IN_PROGRESS, 0);
        for (String status : List.of(InspConstants.TASK_PENDING, InspConstants.TASK_IN_PROGRESS)) {
            task.setTaskStatus(status);
            when(taskMapper.selectById(TASK_ID)).thenReturn(task);
            ServiceException ex = assertThrows(ServiceException.class, () -> service.recordDetail(TASK_ID));
            assertEquals("仅已完成任务可以查看巡检记录", ex.getMessage());
        }
        ServiceException bad = assertThrows(ServiceException.class,
                () -> service.pageRecords(1, 10, null, null, null, null, null, null, null, "MAYBE", null, null));
        assertEquals("结果筛选不合法：MAYBE", bad.getMessage());
    }

    @Test
    void recordDetailReturnsUnfilledItemsAndSummary() {
        InspTask task = task(InspConstants.TASK_COMPLETED, 0);
        task.setTaskSnapshot("{\"planName\":\"消防巡检计划\",\"templateName\":\"消防标准\",\"formStyle\":\"STANDARD\"}");
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        InspTaskItem item = item(1, 0);
        when(taskItemMapper.selectList(any())).thenReturn(List.of(item));
        InspResult result = new InspResult();
        result.setTaskId(TASK_ID);
        result.setTaskItemId(ITEM_ID);
        result.setResultStatus(InspConstants.RESULT_PASS);
        result.setIsAbnormal(0);
        when(resultMapper.selectList(any())).thenReturn(List.of(result));
        when(resultFileMapper.selectList(any())).thenReturn(List.of());

        Map<String, Object> detail = service.recordDetail(TASK_ID);

        @SuppressWarnings("unchecked")
        Map<String, Object> record = (Map<String, Object>) detail.get("record");
        assertNotNull(record);
        assertEquals(InspConstants.RECORD_PASS, record.get("resultStatus"));
        assertEquals(0, record.get("abnormalCount"));
        @SuppressWarnings("unchecked")
        Map<String, Object> snapshot = (Map<String, Object>) detail.get("snapshot");
        assertEquals("消防标准", snapshot.get("templateName"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) detail.get("items");
        assertEquals(1, items.size());
        assertTrue(items.get(0).containsKey("result"));
    }

    private InspTask task(String status, int submitVersion) {
        InspTask task = new InspTask();
        task.setId(TASK_ID);
        task.setTaskCode("TASK-600");
        task.setTaskStatus(status);
        task.setSubmitVersion(submitVersion);
        task.setAssigneeId(2L);
        return task;
    }

    private InspTaskItem item(int required, int requirePhoto) {
        InspTaskItem item = new InspTaskItem();
        item.setId(ITEM_ID);
        item.setTaskId(TASK_ID);
        item.setItemId(500L);
        item.setItemCodeSnapshot("FIRE-01");
        item.setItemNameSnapshot("消防通道");
        item.setDataTypeSnapshot(InspConstants.DATA_TYPE_BOOLEAN);
        item.setCollectionStrategySnapshot(InspConstants.COLLECTION_EDITABLE);
        item.setFieldConfigSnapshot("{\"trueLabel\":\"正常\",\"falseLabel\":\"异常\"}");
        item.setIsRequired(required);
        item.setRequirePhoto(requirePhoto);
        item.setRequireRemark(0);
        item.setAllowNa(0);
        item.setItemStatus(InspConstants.ITEM_PENDING);
        item.setVersion(0);
        return item;
    }

    private InspTaskItem booleanItem(int required, int requirePhoto) {
        return item(required, requirePhoto);
    }

    private String booleanRule(String falseLabel) {
        return "[{\"ruleType\":\"OPTION\",\"ruleExpression\":{\"abnormalValues\":[\"" + falseLabel
                + "\"]},\"resultLevel\":\"MEDIUM\"}]";
    }

    private InspResultInput resultInput(Long taskItemId) {
        InspResultInput input = new InspResultInput();
        input.setTaskItemId(taskItemId);
        return input;
    }
}
