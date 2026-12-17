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
import com.bory.gad.dorm.inspection.domain.DormInspectionItem;
import com.bory.gad.dorm.inspection.domain.DormInspectionPlan;
import com.bory.gad.dorm.inspection.dto.DormInspectionItemQuery;
import com.bory.gad.dorm.inspection.dto.DormInspectionItemRequest;
import com.bory.gad.dorm.inspection.dto.DormInspectionItemStatusRequest;
import com.bory.gad.dorm.inspection.mapper.DormInspectionItemMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionPlanMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionResultMapper;
import com.bory.gad.dorm.inspection.service.impl.DormInspectionItemServiceImpl;
import com.bory.gad.dorm.inspection.service.impl.DormInspectionItemTxService;
import com.bory.gad.dorm.inspection.vo.DormInspectionItemVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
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
 * 宿舍检查项目守卫：字段归一/评分与必检开关校验、同计划编码唯一、CLOSED 计划禁维护、
 * 被检查结果引用禁删、启停状态变更、跨公司隔离与 CAS。
 */
class DormInspectionItemGuardTest extends DormInspectionGuardTestBase {

    private DormInspectionItemMapper itemMapper;

    private DormInspectionPlanMapper planMapper;

    private DormInspectionResultMapper resultMapper;

    private IDormBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private DormInspectionItemServiceImpl service;

    @BeforeEach
    void setUp() {
        itemMapper = mock(DormInspectionItemMapper.class);
        planMapper = mock(DormInspectionPlanMapper.class);
        resultMapper = mock(DormInspectionResultMapper.class);
        businessHistoryService = mock(IDormBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        DormInspectionItemTxService realTx = new DormInspectionItemTxService(itemMapper,
                businessHistoryService, auditTrail, idempotencyGuard);
        service = new DormInspectionItemServiceImpl(realTx, itemMapper, planMapper, resultMapper,
                idempotencyGuard, companyScopeResolver);

        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(itemMapper.insert(any(DormInspectionItem.class))).thenAnswer(invocation -> {
            DormInspectionItem entity = invocation.getArgument(0);
            entity.setId(5101L);
            return 1;
        });
        when(itemMapper.update(isNull(), any())).thenReturn(1);
        when(itemMapper.delete(any())).thenReturn(1);
        when(itemMapper.selectCount(any())).thenReturn(0L);
        when(resultMapper.selectCount(any())).thenReturn(0L);
        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L, "ACTIVE"));
    }

    private static DormInspectionPlan plan(long id, long companyId, String status) {
        DormInspectionPlan plan = new DormInspectionPlan();
        plan.setId(id);
        plan.setCompanyId(companyId);
        plan.setPlanNo("GAD-DIP000009");
        plan.setPlanName("月度卫生检查");
        plan.setInspectionType("HYGIENE");
        plan.setStatus(status);
        return plan;
    }

    private static DormInspectionItem item(long id, long planId, String itemCode, String status) {
        DormInspectionItem item = new DormInspectionItem();
        item.setId(id);
        item.setPlanId(planId);
        item.setItemCode(itemCode);
        item.setItemName("地面卫生");
        item.setItemCategory("HYGIENE");
        item.setCheckDescription("检查地面");
        item.setScoringEnabled(0);
        item.setMaxScore(null);
        item.setRequiredFlag(0);
        item.setSortOrder(1);
        item.setStatus(status);
        item.setCreatedAt(LocalDateTime.of(2026, 7, 1, 10, 0));
        item.setUpdatedAt(LocalDateTime.of(2026, 7, 1, 11, 0));
        return item;
    }

    private static DormInspectionItemRequest itemRequest() {
        DormInspectionItemRequest request = new DormInspectionItemRequest();
        request.setCompanyId(1L);
        request.setPlanId(7101L);
        request.setItemCode(" IT-001 ");
        request.setItemName(" 地面卫生 ");
        request.setItemCategory("hygiene");
        request.setCheckDescription(" 检查地面 ");
        return request;
    }

    private static DormInspectionItemStatusRequest itemStatusRequest(String targetStatus) {
        DormInspectionItemStatusRequest request = new DormInspectionItemStatusRequest();
        request.setTargetStatus(targetStatus);
        return request;
    }

    @Test
    void create_validatesFieldsUniquenessAndClosedPlan() {
        ServiceException nullEx = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertEquals("请求体不能为空", nullEx.getMessage());

        DormInspectionItemRequest noCode = itemRequest();
        noCode.setItemCode(" ");
        ServiceException codeEx = assertThrows(ServiceException.class, () -> service.create(noCode, "k"));
        assertEquals("项目编码不能为空", codeEx.getMessage());

        DormInspectionItemRequest noName = itemRequest();
        noName.setItemName(" ");
        ServiceException nameEx = assertThrows(ServiceException.class, () -> service.create(noName, "k"));
        assertEquals("项目名称不能为空", nameEx.getMessage());

        DormInspectionItemRequest noCategory = itemRequest();
        noCategory.setItemCategory(null);
        ServiceException categoryEx = assertThrows(ServiceException.class,
                () -> service.create(noCategory, "k"));
        assertEquals("项目分类不能为空", categoryEx.getMessage());

        DormInspectionItemRequest badCategory = itemRequest();
        badCategory.setItemCategory("bad");
        ServiceException badCategoryEx = assertThrows(ServiceException.class,
                () -> service.create(badCategory, "k"));
        assertEquals("项目分类不正确：BAD", badCategoryEx.getMessage());

        DormInspectionItemRequest badScoring = itemRequest();
        badScoring.setScoringEnabled(2);
        ServiceException scoringEx = assertThrows(ServiceException.class,
                () -> service.create(badScoring, "k"));
        assertEquals("评分开关只能为 0 或 1", scoringEx.getMessage());

        DormInspectionItemRequest scoringNoMax = itemRequest();
        scoringNoMax.setScoringEnabled(1);
        ServiceException noMaxEx = assertThrows(ServiceException.class,
                () -> service.create(scoringNoMax, "k"));
        assertEquals("启用评分时必须设置最高分", noMaxEx.getMessage());

        DormInspectionItemRequest scoringZero = itemRequest();
        scoringZero.setScoringEnabled(1);
        scoringZero.setMaxScore(BigDecimal.ZERO);
        ServiceException zeroEx = assertThrows(ServiceException.class,
                () -> service.create(scoringZero, "k"));
        assertEquals("最高分必须大于0", zeroEx.getMessage());

        DormInspectionItemRequest disabledNegative = itemRequest();
        disabledNegative.setScoringEnabled(0);
        disabledNegative.setMaxScore(new BigDecimal("-1"));
        ServiceException negativeMaxEx = assertThrows(ServiceException.class,
                () -> service.create(disabledNegative, "k"));
        assertEquals("最高分必须大于0", negativeMaxEx.getMessage());

        DormInspectionItemRequest badRequired = itemRequest();
        badRequired.setRequiredFlag(3);
        ServiceException requiredEx = assertThrows(ServiceException.class,
                () -> service.create(badRequired, "k"));
        assertEquals("必检标记只能为 0 或 1", requiredEx.getMessage());

        DormInspectionItemRequest negativeSort = itemRequest();
        negativeSort.setSortOrder(-1);
        ServiceException sortEx = assertThrows(ServiceException.class,
                () -> service.create(negativeSort, "k"));
        assertEquals("排序号不能为负数", sortEx.getMessage());

        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 2L, "ACTIVE"));
        ServiceException planCompanyEx = assertThrows(ServiceException.class,
                () -> service.create(itemRequest(), "k"));
        assertEquals("检查计划不存在或无权访问", planCompanyEx.getMessage());

        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L, "CLOSED"));
        ServiceException planClosedEx = assertThrows(ServiceException.class,
                () -> service.create(itemRequest(), "k"));
        assertEquals("已关闭(CLOSED)的检查计划不允许维护检查项目", planClosedEx.getMessage());
        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L, "ACTIVE"));

        when(itemMapper.selectCount(any())).thenReturn(1L);
        ServiceException duplicateEx = assertThrows(ServiceException.class,
                () -> service.create(itemRequest(), "k"));
        assertEquals("检查项目编码已存在", duplicateEx.getMessage());
        when(itemMapper.selectCount(any())).thenReturn(0L);

        verify(itemMapper, never()).insert(any(DormInspectionItem.class));
    }

    @Test
    void create_validWritesHistoryAuditIdempotency() {
        DormInspectionItemRequest request = itemRequest();
        request.setScoringEnabled(1);
        request.setMaxScore(new BigDecimal("10.00"));
        request.setRequiredFlag(1);
        request.setSortOrder(2);
        request.setStatus("active");

        String id = service.create(request, "k");
        assertEquals("5101", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<DormInspectionItem> entityCaptor = ArgumentCaptor.forClass(DormInspectionItem.class);
        verify(itemMapper).insert(entityCaptor.capture());
        DormInspectionItem saved = entityCaptor.getValue();
        assertEquals(7101L, saved.getPlanId());
        assertEquals("IT-001", saved.getItemCode());
        assertEquals("地面卫生", saved.getItemName());
        assertEquals("HYGIENE", saved.getItemCategory());
        assertEquals("检查地面", saved.getCheckDescription());
        assertEquals(1, saved.getScoringEnabled());
        assertEquals(new BigDecimal("10.00"), saved.getMaxScore());
        assertEquals(1, saved.getRequiredFlag());
        assertEquals(2, saved.getSortOrder());
        assertEquals("ACTIVE", saved.getStatus());

        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(7101L),
                eq(DormBaseConstants.BIZ_CHANGE_CREATE), isNull(), afterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_ITEM_CREATE_REASON), eq(2L));
        assertTrue(afterCaptor.getValue().contains("\"itemCode\":\"IT-001\""));
        assertTrue(afterCaptor.getValue().contains("\"status\":\"ACTIVE\""));
        assertTrue(afterCaptor.getValue().contains("\"maxScore\":\"10.00\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION_ITEM), eq(7101L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("ACTIVE"),
                eq(DormInspectionConstants.ACTION_ADD), eq(operator),
                eq(DormInspectionConstants.DEFAULT_ITEM_CREATE_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION_ITEM), eq("k"),
                anyString(), eq(5101L), eq(1L), eq(2L));
    }

    @Test
    void update_guardsReplayAndHappyPath() {
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.update(5201L, itemRequest(), "k"));
        assertEquals("检查项目不存在或无权访问", missing.getMessage());

        when(itemMapper.selectById(5201L)).thenReturn(item(5201L, 7101L, "IT-001", "ACTIVE"));
        DormInspectionItemRequest changedPlan = itemRequest();
        changedPlan.setPlanId(9999L);
        ServiceException planChangeEx = assertThrows(ServiceException.class,
                () -> service.update(5201L, changedPlan, "k"));
        assertEquals("检查项目所属检查计划不允许修改", planChangeEx.getMessage());

        DormInspectionItemRequest statusChange = itemRequest();
        statusChange.setStatus("INACTIVE");
        ServiceException statusEx = assertThrows(ServiceException.class,
                () -> service.update(5201L, statusChange, "k"));
        assertEquals("检查项目状态请通过状态变更接口维护", statusEx.getMessage());

        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L, "CLOSED"));
        ServiceException closedEx = assertThrows(ServiceException.class,
                () -> service.update(5201L, itemRequest(), "k"));
        assertEquals("已关闭(CLOSED)的检查计划不允许维护检查项目", closedEx.getMessage());
        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L, "ACTIVE"));

        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 2L, "ACTIVE"));
        ServiceException crossCompanyEx = assertThrows(ServiceException.class,
                () -> service.update(5201L, itemRequest(), "k"));
        assertEquals("检查项目不存在或无权访问", crossCompanyEx.getMessage());
        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L, "ACTIVE"));

        when(itemMapper.selectCount(any())).thenReturn(1L);
        ServiceException duplicateEx = assertThrows(ServiceException.class,
                () -> service.update(5201L, itemRequest(), "k"));
        assertEquals("检查项目编码已存在", duplicateEx.getMessage());
        when(itemMapper.selectCount(any())).thenReturn(0L);

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(7L);
        clearInvocations(itemMapper);
        service.update(5201L, itemRequest(), "k2");
        verify(itemMapper, never()).update(any(), any());
        verify(itemMapper, times(1)).selectById(5201L);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(itemMapper.selectById(5201L)).thenReturn(item(5201L, 7101L, "IT-001", "ACTIVE"));
        DormInspectionItemRequest valid = itemRequest();
        valid.setItemName(" 新名称 ");
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        service.update(5201L, valid, "k");
        verify(itemMapper).update(isNull(), any());
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(7101L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_ITEM_UPDATE_REASON), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"itemName\":\"地面卫生\""));
        assertTrue(afterCaptor.getValue().contains("\"itemName\":\"新名称\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION_ITEM), eq(7101L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("ACTIVE"),
                eq(DormInspectionConstants.ACTION_UPDATE), eq(operator),
                eq(DormInspectionConstants.DEFAULT_ITEM_UPDATE_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION_ITEM), eq("k"),
                anyString(), eq(5201L), eq(1L), eq(2L));

        clearInvocations(itemMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(itemMapper.update(isNull(), any())).thenReturn(0);
        ServiceException casEx = assertThrows(ServiceException.class,
                () -> service.update(5201L, itemRequest(), "k2"));
        assertEquals("检查项目已被他人修改或删除，请刷新后重试", casEx.getMessage());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(),
                any(), any(), any());
    }

    @Test
    void delete_guardsAndHappyPath() {
        ServiceException missing = assertThrows(ServiceException.class, () -> service.delete(1L, 5201L, "k"));
        assertEquals("检查项目不存在或无权访问", missing.getMessage());

        when(itemMapper.selectById(5201L)).thenReturn(item(5201L, 7101L, "IT-001", "ACTIVE"));
        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 2L, "ACTIVE"));
        ServiceException crossCompany = assertThrows(ServiceException.class,
                () -> service.delete(1L, 5201L, "k"));
        assertEquals("检查项目不存在或无权访问", crossCompany.getMessage());

        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L, "CLOSED"));
        ServiceException closedEx = assertThrows(ServiceException.class,
                () -> service.delete(1L, 5201L, "k"));
        assertEquals("已关闭(CLOSED)的检查计划不允许维护检查项目", closedEx.getMessage());
        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L, "ACTIVE"));

        when(resultMapper.selectCount(any())).thenReturn(2L);
        ServiceException refEx = assertThrows(ServiceException.class,
                () -> service.delete(1L, 5201L, "k"));
        assertEquals("检查项目已被检查结果引用，不允许删除", refEx.getMessage());
        when(resultMapper.selectCount(any())).thenReturn(0L);

        when(itemMapper.selectById(5201L)).thenReturn(item(5201L, 7101L, "IT-001", "ACTIVE"));
        service.delete(1L, 5201L, "k");
        verify(itemMapper).delete(any());
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(7101L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_ITEM_DELETE_REASON), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"itemCode\":\"IT-001\""));
        assertTrue(afterCaptor.getValue().contains("\"deleted\":true"));
        assertTrue(afterCaptor.getValue().contains("\"id\":\"5201\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION_ITEM), eq(7101L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("ACTIVE"),
                eq(DormInspectionConstants.ACTION_DELETE), eq(operator),
                eq(DormInspectionConstants.DEFAULT_ITEM_DELETE_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION_ITEM), eq("k"),
                anyString(), eq(5201L), eq(1L), eq(2L));
    }

    @Test
    void changeStatus_guardsAndHappyPath() {
        ServiceException targetNull = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 5201L, itemStatusRequest(null), "k"));
        assertEquals("目标状态不能为空", targetNull.getMessage());

        ServiceException targetBad = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 5201L, itemStatusRequest("bad"), "k"));
        assertEquals("目标状态不正确：BAD", targetBad.getMessage());

        DormInspectionItemStatusRequest mismatchCompany = itemStatusRequest("INACTIVE");
        mismatchCompany.setCompanyId(2L);
        ServiceException mismatch = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 5201L, mismatchCompany, "k"));
        assertEquals("请求体公司ID与路径公司ID不一致", mismatch.getMessage());

        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 5201L, itemStatusRequest("INACTIVE"), "k"));
        assertEquals("检查项目不存在或无权访问", missing.getMessage());

        when(itemMapper.selectById(5201L)).thenReturn(item(5201L, 7101L, "IT-001", "ACTIVE"));
        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 2L, "ACTIVE"));
        ServiceException crossCompany = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 5201L, itemStatusRequest("INACTIVE"), "k"));
        assertEquals("检查项目不存在或无权访问", crossCompany.getMessage());

        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L, "CLOSED"));
        ServiceException closedEx = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 5201L, itemStatusRequest("INACTIVE"), "k"));
        assertEquals("已关闭(CLOSED)的检查计划不允许维护检查项目", closedEx.getMessage());
        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L, "ACTIVE"));

        ServiceException sameEx = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 5201L, itemStatusRequest("active"), "k"));
        assertEquals("检查项目已处于该状态，不允许重复变更", sameEx.getMessage());

        when(itemMapper.selectById(5201L)).thenReturn(item(5201L, 7101L, "IT-001", "ACTIVE"));
        DormInspectionItemStatusRequest aliasInactive = itemStatusRequest(null);
        aliasInactive.setStatus("inactive");
        service.changeStatus(1L, 5201L, aliasInactive, "k");
        verify(itemMapper).update(isNull(), any());
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_INSPECTION), eq(7101L),
                eq(DormBaseConstants.BIZ_CHANGE_STATUS), anyString(), afterCaptor.capture(),
                eq(DormInspectionConstants.DEFAULT_ITEM_STATUS_REASON), eq(2L));
        assertTrue(afterCaptor.getValue().contains("\"status\":\"INACTIVE\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormInspectionConstants.BIZ_INSPECTION_ITEM), eq(7101L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("INACTIVE"),
                eq(DormInspectionConstants.ACTION_STATUS), eq(operator),
                eq(DormInspectionConstants.DEFAULT_ITEM_STATUS_REASON));
        verify(idempotencyGuard).record(eq(DormInspectionConstants.BIZ_INSPECTION_ITEM), eq("k"),
                anyString(), eq(5201L), eq(1L), eq(2L));
    }

    @Test
    void pageAndDetail_companyIsolationAndVoFormatting() {
        ServiceException pageNull = assertThrows(ServiceException.class, () -> service.page(null));
        assertEquals("查询条件不能为空", pageNull.getMessage());
        DormInspectionItemQuery noCompany = new DormInspectionItemQuery();
        ServiceException noCompanyEx = assertThrows(ServiceException.class, () -> service.page(noCompany));
        assertEquals("缺少公司ID", noCompanyEx.getMessage());
        DormInspectionItemQuery noPlan = new DormInspectionItemQuery();
        noPlan.setCompanyId(1L);
        ServiceException noPlanEx = assertThrows(ServiceException.class, () -> service.page(noPlan));
        assertEquals("检查计划ID不能为空", noPlanEx.getMessage());

        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 2L, "ACTIVE"));
        DormInspectionItemQuery crossQuery = new DormInspectionItemQuery();
        crossQuery.setCompanyId(1L);
        crossQuery.setPlanId(7101L);
        ServiceException crossEx = assertThrows(ServiceException.class, () -> service.page(crossQuery));
        assertEquals("检查计划不存在或无权访问", crossEx.getMessage());
        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L, "ACTIVE"));

        DormInspectionItemQuery badCategory = new DormInspectionItemQuery();
        badCategory.setCompanyId(1L);
        badCategory.setPlanId(7101L);
        badCategory.setItemCategory("bad");
        ServiceException badCategoryEx = assertThrows(ServiceException.class,
                () -> service.page(badCategory));
        assertEquals("项目分类不正确：BAD", badCategoryEx.getMessage());

        when(itemMapper.selectPage(any(), any())).thenReturn(null);
        DormInspectionItemQuery emptyQuery = new DormInspectionItemQuery();
        emptyQuery.setCompanyId(1L);
        emptyQuery.setPlanId(7101L);
        assertEquals(0, service.page(emptyQuery).getTotal());

        DormInspectionItem scored = item(5201L, 7101L, "IT-001", "ACTIVE");
        scored.setScoringEnabled(1);
        scored.setMaxScore(new BigDecimal("10.00"));
        scored.setRequiredFlag(1);
        scored.setSortOrder(2);
        Page<DormInspectionItem> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(scored));
        when(itemMapper.selectPage(any(), any())).thenReturn(page);
        DormInspectionItemQuery query = new DormInspectionItemQuery();
        query.setCompanyId(1L);
        query.setPlanId(7101L);
        query.setItemCategory("hygiene");
        query.setStatus("active");
        query.setKeyword("地面");
        var result = service.page(query);
        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        DormInspectionItemVO pageVo = result.getRecords().get(0);
        assertEquals("5201", pageVo.getId());
        assertEquals("7101", pageVo.getPlanId());
        assertEquals("10.00", pageVo.getMaxScore());
        verify(itemMapper, times(2)).selectPage(any(), any());

        ServiceException detailNoCompany = assertThrows(ServiceException.class,
                () -> service.detail(null, 5201L));
        assertEquals("缺少公司ID", detailNoCompany.getMessage());
        ServiceException detailNoId = assertThrows(ServiceException.class, () -> service.detail(1L, null));
        assertEquals("检查项目ID不能为空", detailNoId.getMessage());
        when(itemMapper.selectById(5201L)).thenReturn(null);
        ServiceException detailMissing = assertThrows(ServiceException.class,
                () -> service.detail(1L, 5201L));
        assertEquals("检查项目不存在或无权访问", detailMissing.getMessage());

        when(itemMapper.selectById(5201L)).thenReturn(scored);
        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 2L, "ACTIVE"));
        ServiceException detailCross = assertThrows(ServiceException.class,
                () -> service.detail(1L, 5201L));
        assertEquals("检查项目不存在或无权访问", detailCross.getMessage());

        when(planMapper.selectById(7101L)).thenReturn(plan(7101L, 1L, "ACTIVE"));
        DormInspectionItemVO vo = service.detail(1L, 5201L);
        assertEquals("5201", vo.getId());
        assertEquals("7101", vo.getPlanId());
        assertEquals("IT-001", vo.getItemCode());
        assertEquals("地面卫生", vo.getItemName());
        assertEquals("HYGIENE", vo.getItemCategory());
        assertEquals("检查地面", vo.getCheckDescription());
        assertEquals(1, vo.getScoringEnabled());
        assertEquals("10.00", vo.getMaxScore());
        assertEquals(1, vo.getRequiredFlag());
        assertEquals(2, vo.getSortOrder());
        assertEquals("ACTIVE", vo.getStatus());
        assertEquals("2026-07-01 10:00:00", vo.getCreatedAt());
        assertEquals("2026-07-01 11:00:00", vo.getUpdatedAt());
    }
}
