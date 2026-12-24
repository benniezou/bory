package com.bory.gad.affair.inspection;

import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.Affair2BGuardTestBase;
import com.bory.gad.affair.Affair2BTestSupport;
import com.bory.gad.affair.inspection.constants.InspectionConstants;
import com.bory.gad.affair.inspection.domain.AffairInspectionItem;
import com.bory.gad.affair.inspection.domain.AffairInspectionPlan;
import com.bory.gad.affair.inspection.dto.InspectionItemInput;
import com.bory.gad.affair.inspection.dto.InspectionItemsReplaceRequest;
import com.bory.gad.affair.inspection.dto.InspectionPlanQuery;
import com.bory.gad.affair.inspection.dto.InspectionPlanUpsertRequest;
import com.bory.gad.affair.inspection.mapper.AffairInspectionPlanMapper;
import com.bory.gad.affair.inspection.service.impl.AffairInspectionPlanServiceImpl;
import com.bory.gad.affair.inspection.service.impl.InspectionTxService;
import com.bory.gad.affair.inspection.vo.InspectionItemVO;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 巡检计划：编码自动生成、默认 DRAFT/AD_HOC、日期区间校验、状态流转守卫、CLOSED 不可改不可维护项目、
 * 项目编码自动生成与已有编码保留、必填/枚举校验。
 */
class InspectionPlanGuardTest extends Affair2BGuardTestBase {

    private InspectionTxService txService;

    private AffairInspectionPlanMapper planMapper;

    private IdempotencyGuard idempotencyGuard;

    private BusinessNumberGenerator numberGenerator;

    private AffairInspectionPlanServiceImpl service;

    @BeforeAll
    static void initTables() {
        Affair2BTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(InspectionTxService.class);
        planMapper = mock(AffairInspectionPlanMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        service = new AffairInspectionPlanServiceImpl(txService, planMapper, idempotencyGuard, numberGenerator);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(InspectionConstants.NUMBER_PLAN, null)).thenReturn("XJB202612200001");
        when(numberGenerator.next(InspectionConstants.NUMBER_ITEM, null)).thenReturn("XJBX202612200001");
    }

    private InspectionPlanUpsertRequest createRequest() {
        InspectionPlanUpsertRequest request = new InspectionPlanUpsertRequest();
        request.setPlanCode("PLAN-001");
        request.setPlanName("办公环境巡检");
        request.setInspectionType("safety");
        return request;
    }

    private AffairInspectionPlan plan(long id, String status) {
        AffairInspectionPlan plan = new AffairInspectionPlan();
        plan.setId(id);
        plan.setPlanCode("PLAN-001");
        plan.setPlanName("办公环境巡检");
        plan.setInspectionType(InspectionConstants.TYPE_SAFETY);
        plan.setFrequencyType(InspectionConstants.FREQUENCY_WEEKLY);
        plan.setPlanStatus(status);
        return plan;
    }

    private InspectionItemInput itemInput(String code, String name) {
        InspectionItemInput input = new InspectionItemInput();
        input.setItemCode(code);
        input.setItemName(name);
        return input;
    }

    private InspectionItemsReplaceRequest itemsRequest(InspectionItemInput... inputs) {
        InspectionItemsReplaceRequest request = new InspectionItemsReplaceRequest();
        request.setItems(new ArrayList<>(Arrays.asList(inputs)));
        return request;
    }

    private AffairInspectionItem item(long id, String code, String name) {
        AffairInspectionItem item = new AffairInspectionItem();
        item.setId(id);
        item.setPlanId(40L);
        item.setItemCode(code);
        item.setItemName(name);
        item.setResultType(InspectionConstants.RESULT_TYPE_PASS_FAIL);
        item.setRequiredFlag(1);
        item.setStatus(InspectionConstants.ITEM_STATUS_ACTIVE);
        item.setSortOrder(1);
        return item;
    }

    @Test
    void create_generatesDraftPlanWithDefaults() {
        when(txService.createPlan(any(AffairInspectionPlan.class), eq(operator), eq("k"), anyString())).thenReturn(40L);
        String result = service.create(createRequest(), "k");
        assertEquals("40", result);
        ArgumentCaptor<AffairInspectionPlan> captor = ArgumentCaptor.forClass(AffairInspectionPlan.class);
        verify(txService).createPlan(captor.capture(), eq(operator), eq("k"), anyString());
        AffairInspectionPlan saved = captor.getValue();
        assertEquals("XJB202612200001", saved.getPlanCode());
        assertEquals(InspectionConstants.PLAN_STATUS_DRAFT, saved.getPlanStatus());
        assertEquals(InspectionConstants.TYPE_SAFETY, saved.getInspectionType());
        assertEquals(InspectionConstants.FREQUENCY_AD_HOC, saved.getFrequencyType());
        assertEquals(2L, saved.getCreatedBy());
        verify(numberGenerator).next(InspectionConstants.NUMBER_PLAN, null);
        verify(planMapper, never()).selectCount(any());
    }

    @Test
    void create_validatesRequiredFieldsAndDates() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));
        InspectionPlanUpsertRequest noName = createRequest();
        noName.setPlanName(" ");
        ServiceException exName = assertThrows(ServiceException.class, () -> service.create(noName, "k"));
        assertTrue(exName.getMessage().contains("巡检计划名称不能为空"));
        InspectionPlanUpsertRequest badType = createRequest();
        badType.setInspectionType("FIRE");
        ServiceException exType = assertThrows(ServiceException.class, () -> service.create(badType, "k"));
        assertTrue(exType.getMessage().contains("巡检类型不正确，仅支持 OFFICE_ENVIRONMENT/CLEANLINESS/SAFETY/PUBLIC_AREA/OTHER"));
        InspectionPlanUpsertRequest badFrequency = createRequest();
        badFrequency.setFrequencyType("HOURLY");
        ServiceException exFrequency = assertThrows(ServiceException.class, () -> service.create(badFrequency, "k"));
        assertTrue(exFrequency.getMessage().contains("巡检频次不正确，仅支持 DAILY/WEEKLY/MONTHLY/QUARTERLY/AD_HOC"));
        InspectionPlanUpsertRequest badDates = createRequest();
        badDates.setEffectiveFrom(LocalDate.of(2026, 12, 31));
        badDates.setEffectiveTo(LocalDate.of(2026, 1, 1));
        ServiceException exDates = assertThrows(ServiceException.class, () -> service.create(badDates, "k"));
        assertTrue(exDates.getMessage().contains("生效日期不能晚于失效日期"));
        verify(txService, never()).createPlan(any(), any(), any(), any());
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void update_rejectsClosedAndMissingPlan() {
        InspectionPlanUpsertRequest request = createRequest();
        when(txService.selectPlanInCompany(40L)).thenReturn(plan(40L, InspectionConstants.PLAN_STATUS_CLOSED));
        ServiceException exClosed = assertThrows(ServiceException.class, () -> service.update(40L, request, "k"));
        assertTrue(exClosed.getMessage().contains("已关闭的巡检计划不可修改，当前状态：CLOSED"));
        verify(txService, never()).updatePlan(any(), any(), any(), any(), any());
        when(txService.selectPlanInCompany(41L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.update(41L, request, "k"));
        assertTrue(exMissing.getMessage().contains("巡检计划不存在或无权访问"));
        ServiceException exId = assertThrows(ServiceException.class, () -> service.update(null, request, "k"));
        assertTrue(exId.getMessage().contains("巡检计划ID不能为空"));
    }

    @Test
    void update_ignoresRequestCodeAndKeepsGeneratedCode() {
        InspectionPlanUpsertRequest request = createRequest();
        request.setPlanCode("PLAN-002");
        AffairInspectionPlan current = plan(40L, InspectionConstants.PLAN_STATUS_ACTIVE);
        when(txService.selectPlanInCompany(40L)).thenReturn(current);
        service.update(40L, request, "k");
        ArgumentCaptor<AffairInspectionPlan> captor = ArgumentCaptor.forClass(AffairInspectionPlan.class);
        verify(txService).updatePlan(eq(current), captor.capture(), eq(operator), eq("k"), anyString());
        AffairInspectionPlan patch = captor.getValue();
        assertEquals(40L, patch.getId());
        assertEquals(null, patch.getPlanCode());
        assertNotNull(patch.getUpdatedAt());
        verify(planMapper, never()).selectCount(any());
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void changeStatus_guardsAllowedTransitions() {
        ServiceException exBlank = assertThrows(ServiceException.class, () -> service.changeStatus(40L, " ", "k"));
        assertTrue(exBlank.getMessage().contains("目标状态不能为空"));
        ServiceException exInvalid = assertThrows(ServiceException.class, () -> service.changeStatus(40L, "FROZEN", "k"));
        assertTrue(exInvalid.getMessage().contains("目标巡检计划状态不正确，仅支持 DRAFT/ACTIVE/SUSPENDED/CLOSED"));
        when(txService.selectPlanInCompany(40L)).thenReturn(plan(40L, InspectionConstants.PLAN_STATUS_DRAFT));
        ServiceException exDraft = assertThrows(ServiceException.class, () -> service.changeStatus(40L, "CLOSED", "k"));
        assertTrue(exDraft.getMessage().contains("巡检计划状态不能从 DRAFT 变更为 CLOSED"));
        when(txService.selectPlanInCompany(41L)).thenReturn(plan(41L, InspectionConstants.PLAN_STATUS_CLOSED));
        ServiceException exClosed = assertThrows(ServiceException.class, () -> service.changeStatus(41L, "ACTIVE", "k"));
        assertTrue(exClosed.getMessage().contains("巡检计划状态不能从 CLOSED 变更为 ACTIVE"));
        verify(txService, never()).transitionPlan(any(), any(), any(), any(), any(), any(), any(), any());
        when(txService.selectPlanInCompany(42L)).thenReturn(plan(42L, InspectionConstants.PLAN_STATUS_DRAFT));
        service.changeStatus(42L, "active", "k");
        verify(txService).transitionPlan(eq(42L), eq(InspectionConstants.PLAN_STATUS_DRAFT), eq(InspectionConstants.PLAN_STATUS_ACTIVE), eq(InspectionConstants.ACTION_STATUS), isNull(), eq(operator), eq("k"), anyString());
    }

    @Test
    void replaceItems_validatesItems() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.replaceItems(40L, null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));
        InspectionItemsReplaceRequest withNullItem = new InspectionItemsReplaceRequest();
        withNullItem.setItems(new ArrayList<>(Collections.singletonList(null)));
        ServiceException exNullItem = assertThrows(ServiceException.class, () -> service.replaceItems(40L, withNullItem, "k"));
        assertTrue(exNullItem.getMessage().contains("巡检项目内容不能为空"));
        InspectionItemInput noName = itemInput("ITEM-01", " ");
        ServiceException exNoName = assertThrows(ServiceException.class, () -> service.replaceItems(40L, itemsRequest(noName), "k"));
        assertTrue(exNoName.getMessage().contains("检查项目名称不能为空"));
        InspectionItemInput longRange = itemInput("ITEM-01", "消防通道");
        longRange.setValueRange("A".repeat(256));
        ServiceException exRange = assertThrows(ServiceException.class, () -> service.replaceItems(40L, itemsRequest(longRange), "k"));
        assertTrue(exRange.getMessage().contains("值区间超长，最多 255 字符"));
        InspectionItemInput badResultType = itemInput("ITEM-01", "消防通道");
        badResultType.setResultType("BOOLEAN");
        ServiceException exResultType = assertThrows(ServiceException.class, () -> service.replaceItems(40L, itemsRequest(badResultType), "k"));
        assertTrue(exResultType.getMessage().contains("检查结果类型不正确，仅支持 PASS_FAIL/YES_NO/NUMBER/TEXT"));
        InspectionItemInput badFlag = itemInput("ITEM-01", "消防通道");
        badFlag.setRequiredFlag(2);
        ServiceException exFlag = assertThrows(ServiceException.class, () -> service.replaceItems(40L, itemsRequest(badFlag), "k"));
        assertTrue(exFlag.getMessage().contains("是否必检只能为 0 或 1"));
        InspectionItemInput badSeverity = itemInput("ITEM-01", "消防通道");
        badSeverity.setFailureSeverity("URGENT");
        ServiceException exSeverity = assertThrows(ServiceException.class, () -> service.replaceItems(40L, itemsRequest(badSeverity), "k"));
        assertTrue(exSeverity.getMessage().contains("问题严重程度不正确，仅支持 LOW/NORMAL/HIGH/CRITICAL"));
        verify(txService, never()).replaceItems(any(), any(), any(), any(), any());
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void replaceItems_rejectsClosedPlan() {
        when(txService.selectPlanInCompany(40L)).thenReturn(plan(40L, InspectionConstants.PLAN_STATUS_CLOSED));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.replaceItems(40L, itemsRequest(itemInput("ITEM-01", "消防通道")), "k"));
        assertTrue(ex.getMessage().contains("已关闭的巡检计划不可维护巡检项目，当前状态：CLOSED"));
        verify(txService, never()).replaceItems(any(), any(), any(), any(), any());
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void replaceItems_savesActiveItemsWithGeneratedCodeAndDefaults() {
        when(txService.selectPlanInCompany(40L)).thenReturn(plan(40L, InspectionConstants.PLAN_STATUS_ACTIVE));
        AffairInspectionItem returned = item(500L, "XJBX202612200001", "消防通道");
        returned.setValueRange("0-100");
        when(txService.listItems(40L)).thenReturn(Collections.emptyList(), Collections.singletonList(returned));
        InspectionItemInput input = itemInput("", "消防通道");
        input.setValueRange(" 0-100 ");
        List<InspectionItemVO> result = service.replaceItems(40L, itemsRequest(input), "k");
        assertEquals(1, result.size());
        assertEquals("XJBX202612200001", result.get(0).getItemCode());
        assertEquals("消防通道", result.get(0).getItemName());
        assertEquals("0-100", result.get(0).getValueRange());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AffairInspectionItem>> captor = ArgumentCaptor.forClass(List.class);
        verify(txService).replaceItems(any(AffairInspectionPlan.class), captor.capture(), eq(operator), eq("k"), anyString());
        List<AffairInspectionItem> saved = captor.getValue();
        assertEquals(1, saved.size());
        AffairInspectionItem savedItem = saved.get(0);
        assertEquals("XJBX202612200001", savedItem.getItemCode());
        assertEquals("0-100", savedItem.getValueRange());
        assertEquals(InspectionConstants.RESULT_TYPE_PASS_FAIL, savedItem.getResultType());
        assertEquals(1, savedItem.getRequiredFlag());
        assertEquals(1, savedItem.getSortOrder());
        assertEquals(InspectionConstants.ITEM_STATUS_ACTIVE, savedItem.getStatus());
        assertEquals("消防通道", savedItem.getItemName());
        verify(numberGenerator).next(InspectionConstants.NUMBER_ITEM, null);
    }

    @Test
    void replaceItems_preservesExistingCodesAndGeneratesForNewItems() {
        when(txService.selectPlanInCompany(40L)).thenReturn(plan(40L, InspectionConstants.PLAN_STATUS_ACTIVE));
        AffairInspectionItem existing = item(500L, "XJBX202612190001", "消防通道");
        when(txService.listItems(40L)).thenReturn(Collections.singletonList(existing));
        when(numberGenerator.next(InspectionConstants.NUMBER_ITEM, null)).thenReturn("XJBX202612200002");
        InspectionItemInput keep = itemInput("XJBX202612190001", "消防通道");
        keep.setValueRange("0-100");
        InspectionItemInput fresh = itemInput("MANUAL-CODE", "灭火器");
        fresh.setSortOrder(2);
        service.replaceItems(40L, itemsRequest(keep, fresh), "k");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AffairInspectionItem>> captor = ArgumentCaptor.forClass(List.class);
        verify(txService).replaceItems(any(AffairInspectionPlan.class), captor.capture(), eq(operator), eq("k"), anyString());
        List<AffairInspectionItem> saved = captor.getValue();
        assertEquals(2, saved.size());
        assertEquals("XJBX202612190001", saved.get(0).getItemCode());
        assertEquals("XJBX202612200002", saved.get(1).getItemCode());
        verify(numberGenerator).next(InspectionConstants.NUMBER_ITEM, null);
    }

    @Test
    void replaceItems_fingerprintIgnoresRequestedItemCode() {
        when(txService.selectPlanInCompany(40L)).thenReturn(plan(40L, InspectionConstants.PLAN_STATUS_ACTIVE));
        when(txService.listItems(40L)).thenReturn(Collections.singletonList(item(500L, "XJBX202612190001", "消防通道")));
        service.replaceItems(40L, itemsRequest(itemInput("XJBX202612190001", "消防通道")), "k");
        service.replaceItems(40L, itemsRequest(itemInput("", "消防通道")), "k");
        ArgumentCaptor<String> fingerprint = ArgumentCaptor.forClass(String.class);
        verify(idempotencyGuard, times(2))
                .findReplayResult(eq(InspectionConstants.BIZ_PLAN), eq("k"), fingerprint.capture());
        assertEquals(fingerprint.getAllValues().get(0), fingerprint.getAllValues().get(1));
        verify(numberGenerator, times(1)).next(InspectionConstants.NUMBER_ITEM, null);
    }

    @Test
    void items_requiresExistingPlanAndCompany() {
        ServiceException exPlanId = assertThrows(ServiceException.class, () -> service.items(null));
        assertTrue(exPlanId.getMessage().contains("巡检计划ID不能为空"));
        when(txService.selectPlanInCompany(40L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.items(40L));
        assertTrue(exMissing.getMessage().contains("巡检计划不存在或无权访问"));
    }

    @Test
    void page_requiresQueryAndCompany() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(exNull.getMessage().contains("查询条件不能为空"));
    }

    @Test
    void idempotentReplaySkipsCreateAndReplaceItems() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(40L);
        assertEquals("40", service.create(createRequest(), "k"));
        verify(planMapper, never()).selectCount(any());
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).createPlan(any(), any(), any(), any());
        when(txService.listItems(40L)).thenReturn(Collections.singletonList(item(500L, "ITEM-01", "消防通道")));
        List<InspectionItemVO> replayed = service.replaceItems(40L, itemsRequest(itemInput("ITEM-01", "消防通道")), "k");
        assertEquals(1, replayed.size());
        verify(txService, never()).selectPlanInCompany(any());
        verify(txService, never()).replaceItems(any(), any(), any(), any(), any());
        verify(numberGenerator, never()).next(anyString(), any());
    }
}
