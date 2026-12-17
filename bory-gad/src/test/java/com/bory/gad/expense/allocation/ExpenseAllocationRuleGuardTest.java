package com.bory.gad.expense.allocation;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.expense.allocation.constants.ExpenseAllocationConstants;
import com.bory.gad.expense.allocation.domain.ExpenseAllocationRule;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationPreviewItem;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRulePreviewRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRuleQuery;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRuleStatusRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRuleUpsertRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRuleVersionRequest;
import com.bory.gad.expense.allocation.mapper.ExpenseAllocationRuleMapper;
import com.bory.gad.expense.allocation.service.impl.ExpenseAllocationRuleServiceImpl;
import com.bory.gad.expense.allocation.service.impl.ExpenseAllocationRuleTxService;
import com.bory.gad.expense.allocation.vo.ExpenseAllocationPreviewLineVO;
import com.bory.gad.expense.allocation.vo.ExpenseAllocationRulePreviewVO;
import com.bory.gad.expense.allocation.vo.ExpenseAllocationRuleVO;
import com.bory.gad.expense.base.domain.ExpenseCategory;
import com.bory.gad.expense.base.mapper.ExpenseCategoryMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * 费用分摊规则守卫：(company_id, rule_code, rule_version) 唯一、规则类型/版本/生效区间/JSON 校验、
 * 分类同公司校验、仅 DRAFT 可编辑、状态机 DRAFT→ACTIVE/INACTIVE 与 ACTIVE↔INACTIVE、
 * 新版本升级（旧版本保留）、试算比例合计=1 与尾差归最后一行、幂等回放与审计留痕。
 */
class ExpenseAllocationRuleGuardTest extends ExpenseAllocationGuardTestBase {

    private ExpenseAllocationRuleMapper ruleMapper;
    private ExpenseCategoryMapper categoryMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ExpenseAllocationRuleServiceImpl service;

    @BeforeEach
    void setUp() {
        ruleMapper = mock(ExpenseAllocationRuleMapper.class);
        categoryMapper = mock(ExpenseCategoryMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ExpenseAllocationRuleTxService realTx = new ExpenseAllocationRuleTxService(ruleMapper,
                auditTrail, idempotencyGuard);
        service = new ExpenseAllocationRuleServiceImpl(realTx, ruleMapper, categoryMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(ruleMapper.selectCount(any())).thenReturn(0L);
        when(ruleMapper.insert(any(ExpenseAllocationRule.class))).thenAnswer(invocation -> {
            ExpenseAllocationRule entity = invocation.getArgument(0);
            entity.setId(5001L);
            return 1;
        });
        when(ruleMapper.update(isNull(), any())).thenReturn(1);
        when(categoryMapper.selectById(10L)).thenReturn(category(10L, 1L));
    }

    private static ExpenseCategory category(long id, long companyId) {
        ExpenseCategory category = new ExpenseCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setCategoryName("差旅费");
        category.setStatus("ACTIVE");
        return category;
    }

    private static ExpenseAllocationRuleUpsertRequest request() {
        ExpenseAllocationRuleUpsertRequest request = new ExpenseAllocationRuleUpsertRequest();
        request.setCompanyId(1L);
        request.setRuleCode(" rule-001 ");
        request.setRuleName(" 差旅分摊规则 ");
        request.setRuleType("equal");
        request.setSourceDomain("gad");
        request.setExpenseCategoryId(10L);
        request.setAllocationBasis("人数");
        request.setRuleConfig("{\"key\":\"value\"}");
        request.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        request.setEffectiveTo(LocalDate.of(2026, 12, 31));
        return request;
    }

    private static ExpenseAllocationRule rule(long id, long companyId, String status, int version) {
        ExpenseAllocationRule rule = new ExpenseAllocationRule();
        rule.setId(id);
        rule.setCompanyId(companyId);
        rule.setRuleCode("RULE-001");
        rule.setRuleName("差旅分摊规则");
        rule.setRuleType("EQUAL");
        rule.setSourceDomain("GAD");
        rule.setExpenseCategoryId(10L);
        rule.setAllocationBasis("人数");
        rule.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        rule.setRuleStatus(status);
        rule.setRuleVersion(version);
        rule.setCreatedBy(9L);
        return rule;
    }

    private static ExpenseAllocationPreviewItem item(long targetCompanyId, String ratio,
                                                     String basisValue) {
        ExpenseAllocationPreviewItem item = new ExpenseAllocationPreviewItem();
        item.setTargetCompanyId(targetCompanyId);
        item.setTargetDepartmentId(5L);
        item.setTargetCostCenter("CC01");
        if (ratio != null) {
            item.setRatio(new BigDecimal(ratio));
        }
        if (basisValue != null) {
            item.setBasisValue(new BigDecimal(basisValue));
        }
        return item;
    }

    private static ExpenseAllocationRulePreviewRequest previewRequest(String totalAmount,
                                                                     List<ExpenseAllocationPreviewItem> items) {
        ExpenseAllocationRulePreviewRequest request = new ExpenseAllocationRulePreviewRequest();
        request.setCompanyId(1L);
        request.setTotalAmount(new BigDecimal(totalAmount));
        request.setItems(items);
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_defaultsVersionDraftUppercasesCodeAndRecordsAudit() {
        String id = service.create(request(), "k");
        assertEquals("5001", id);
        ArgumentCaptor<ExpenseAllocationRule> captor =
                ArgumentCaptor.forClass(ExpenseAllocationRule.class);
        verify(ruleMapper).insert(captor.capture());
        ExpenseAllocationRule saved = captor.getValue();
        assertEquals("RULE-001", saved.getRuleCode());
        assertEquals("差旅分摊规则", saved.getRuleName());
        assertEquals("EQUAL", saved.getRuleType());
        assertEquals("GAD", saved.getSourceDomain());
        assertEquals(1, saved.getRuleVersion());
        assertEquals("DRAFT", saved.getRuleStatus());
        assertEquals(LocalDate.of(2026, 1, 1), saved.getEffectiveFrom());
        assertEquals(LocalDate.of(2026, 12, 31), saved.getEffectiveTo());
        assertEquals(2L, saved.getCreatedBy());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseAllocationConstants.BIZ_ALLOCATION_RULE),
                eq(5001L), eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"), eq("CREATE"),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(ExpenseAllocationConstants.BIZ_ALLOCATION_RULE),
                eq("k"), anyString(), eq(5001L), eq(1L), eq(2L));
    }

    @Test
    void create_rejectsBlankRuleCode() {
        ExpenseAllocationRuleUpsertRequest request = request();
        request.setRuleCode("  ");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("分摊规则编码不能为空", ex.getMessage());
        verify(ruleMapper, never()).insert(any(ExpenseAllocationRule.class));
    }

    @Test
    void create_rejectsInvalidRuleType() {
        ExpenseAllocationRuleUpsertRequest request = request();
        request.setRuleType("BAD");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("分摊规则类型不正确：BAD", ex.getMessage());
    }

    @Test
    void create_rejectsNonPositiveRuleVersion() {
        ExpenseAllocationRuleUpsertRequest request = request();
        request.setRuleVersion(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("规则版本必须为正整数", ex.getMessage());
    }

    @Test
    void create_rejectsMissingEffectiveFrom() {
        ExpenseAllocationRuleUpsertRequest request = request();
        request.setEffectiveFrom(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("生效日期不能为空", ex.getMessage());
    }

    @Test
    void create_rejectsEffectiveFromAfterEffectiveTo() {
        ExpenseAllocationRuleUpsertRequest request = request();
        request.setEffectiveFrom(LocalDate.of(2026, 6, 1));
        request.setEffectiveTo(LocalDate.of(2026, 5, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("生效日期不能晚于失效日期", ex.getMessage());
    }

    @Test
    void create_rejectsInvalidJsonConfig() {
        ExpenseAllocationRuleUpsertRequest request = request();
        request.setRuleConfig("{bad-json");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("分摊规则配置必须是合法的 JSON", ex.getMessage());
    }

    @Test
    void create_rejectsCategoryOfOtherCompany() {
        when(categoryMapper.selectById(10L)).thenReturn(category(10L, 2L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertEquals("费用分类不存在或无权访问", ex.getMessage());
    }

    @Test
    void create_rejectsDuplicateCodeAndVersion() {
        when(ruleMapper.selectCount(any())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertEquals("费用分摊规则编码及版本已存在", ex.getMessage());
        verify(ruleMapper, never()).insert(any(ExpenseAllocationRule.class));
    }

    @Test
    void create_replaysExistingIdWhenIdempotencyHit() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(9001L);
        String id = service.create(request(), "k");
        assertEquals("9001", id);
        verify(ruleMapper, never()).selectCount(any());
        verify(ruleMapper, never()).insert(any(ExpenseAllocationRule.class));
    }

    @Test
    void create_translatesDuplicateKeyException() {
        when(ruleMapper.insert(any(ExpenseAllocationRule.class)))
                .thenThrow(new org.springframework.dao.DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertEquals("费用分摊规则编码及版本已存在", ex.getMessage());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsNonDraftRule() {
        ExpenseAllocationRule current = rule(5001L, 1L, "ACTIVE", 1);
        when(ruleMapper.selectById(5001L)).thenReturn(current);
        ExpenseAllocationRuleUpsertRequest request = request();
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(5001L, request, "k"));
        assertEquals("仅草稿(DRAFT)状态的分摊规则允许修改，当前状态：ACTIVE", ex.getMessage());
        verify(ruleMapper, never()).update(isNull(), any());
    }

    @Test
    void update_rejectsRuleCodeChange() {
        when(ruleMapper.selectById(5001L)).thenReturn(rule(5001L, 1L, "DRAFT", 1));
        ExpenseAllocationRuleUpsertRequest request = request();
        request.setRuleCode("RULE-002");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(5001L, request, "k"));
        assertEquals("分摊规则编码不允许修改", ex.getMessage());
    }

    @Test
    void update_rejectsRuleVersionChange() {
        when(ruleMapper.selectById(5001L)).thenReturn(rule(5001L, 1L, "DRAFT", 1));
        ExpenseAllocationRuleUpsertRequest request = request();
        request.setRuleVersion(2);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(5001L, request, "k"));
        assertEquals("分摊规则版本不允许修改", ex.getMessage());
    }

    @Test
    void update_draftRulePersistsAndRecordsAudit() {
        ExpenseAllocationRule current = rule(5001L, 1L, "DRAFT", 1);
        when(ruleMapper.selectById(5001L)).thenReturn(current);
        ExpenseAllocationRuleUpsertRequest request = request();
        request.setRuleName("新版规则名称");
        request.setRuleType("fixed_ratio");
        service.update(5001L, request, "k");
        verify(ruleMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseAllocationConstants.BIZ_ALLOCATION_RULE),
                eq(5001L), eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"), eq("UPDATE"),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(ExpenseAllocationConstants.BIZ_ALLOCATION_RULE),
                eq("k"), anyString(), eq(5001L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ 状态机

    @Test
    void changeStatus_draftToActiveAllowed() {
        when(ruleMapper.selectById(5001L)).thenReturn(rule(5001L, 1L, "DRAFT", 1));
        ExpenseAllocationRuleStatusRequest request = new ExpenseAllocationRuleStatusRequest();
        request.setStatus("active");
        service.changeStatus(1L, 5001L, request, "k");
        verify(ruleMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseAllocationConstants.BIZ_ALLOCATION_RULE),
                eq(5001L), eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("ACTIVE"),
                eq("STATUS_CHANGE"), eq(operator), anyString());
    }

    @Test
    void changeStatus_activeToInactiveAllowed() {
        when(ruleMapper.selectById(5001L)).thenReturn(rule(5001L, 1L, "ACTIVE", 1));
        ExpenseAllocationRuleStatusRequest request = new ExpenseAllocationRuleStatusRequest();
        request.setStatus("INACTIVE");
        service.changeStatus(1L, 5001L, request, "k");
        verify(ruleMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseAllocationConstants.BIZ_ALLOCATION_RULE),
                eq(5001L), eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("INACTIVE"),
                eq("STATUS_CHANGE"), eq(operator), anyString());
    }

    @Test
    void changeStatus_inactiveToActiveAllowed() {
        when(ruleMapper.selectById(5001L)).thenReturn(rule(5001L, 1L, "INACTIVE", 1));
        ExpenseAllocationRuleStatusRequest request = new ExpenseAllocationRuleStatusRequest();
        request.setStatus("ACTIVE");
        service.changeStatus(1L, 5001L, request, "k");
        verify(ruleMapper).update(isNull(), any());
    }

    @Test
    void changeStatus_activeToDraftRejected() {
        when(ruleMapper.selectById(5001L)).thenReturn(rule(5001L, 1L, "ACTIVE", 1));
        ExpenseAllocationRuleStatusRequest request = new ExpenseAllocationRuleStatusRequest();
        request.setStatus("DRAFT");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 5001L, request, "k"));
        assertEquals("规则状态不允许从 ACTIVE 变更为 DRAFT", ex.getMessage());
        verify(ruleMapper, never()).update(isNull(), any());
    }

    @Test
    void changeStatus_invalidTargetStatusRejected() {
        ExpenseAllocationRuleStatusRequest request = new ExpenseAllocationRuleStatusRequest();
        request.setStatus("archived");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 5001L, request, "k"));
        assertEquals("规则状态不正确：ARCHIVED", ex.getMessage());
    }

    @Test
    void changeStatus_companyConflictRejected() {
        ExpenseAllocationRuleStatusRequest request = new ExpenseAllocationRuleStatusRequest();
        request.setCompanyId(2L);
        request.setStatus("ACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 5001L, request, "k"));
        assertEquals("请求体公司ID与路径公司ID不一致", ex.getMessage());
    }

    // ------------------------------------------------------------ 版本升级

    @Test
    void createVersion_activeRuleCreatesNextDraftAndKeepsOldVersions() {
        when(ruleMapper.selectById(5001L)).thenReturn(rule(5001L, 1L, "ACTIVE", 1));
        ExpenseAllocationRule v1 = rule(5001L, 1L, "ACTIVE", 1);
        ExpenseAllocationRule v2 = rule(5002L, 1L, "INACTIVE", 2);
        when(ruleMapper.selectList(any())).thenReturn(List.of(v1, v2));
        ExpenseAllocationRuleVersionRequest request = new ExpenseAllocationRuleVersionRequest();
        request.setRuleName("规则V3");
        request.setRuleType("QUANTITY");
        String id = service.createVersion(1L, 5001L, request, "k");
        assertEquals("5001", id);
        ArgumentCaptor<ExpenseAllocationRule> captor =
                ArgumentCaptor.forClass(ExpenseAllocationRule.class);
        verify(ruleMapper).insert(captor.capture());
        ExpenseAllocationRule saved = captor.getValue();
        assertEquals("RULE-001", saved.getRuleCode());
        assertEquals(3, saved.getRuleVersion());
        assertEquals("DRAFT", saved.getRuleStatus());
        assertEquals("规则V3", saved.getRuleName());
        assertEquals("QUANTITY", saved.getRuleType());
        assertEquals(LocalDate.of(2026, 1, 1), saved.getEffectiveFrom());
        verify(ruleMapper, never()).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseAllocationConstants.BIZ_ALLOCATION_RULE),
                eq(5001L), eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"), eq("NEW_VERSION"),
                eq(operator), anyString());
    }

    @Test
    void createVersion_draftRuleRejected() {
        when(ruleMapper.selectById(5001L)).thenReturn(rule(5001L, 1L, "DRAFT", 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createVersion(1L, 5001L,
                        new ExpenseAllocationRuleVersionRequest(), "k"));
        assertTrue(ex.getMessage().contains("仅已生效(ACTIVE)或已停用(INACTIVE)的分摊规则允许升级版本"));
        verify(ruleMapper, never()).insert(any(ExpenseAllocationRule.class));
    }

    @Test
    void createVersion_idempotencyReplayReturnsExistingId() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(9012L);
        String id = service.createVersion(1L, 5001L,
                new ExpenseAllocationRuleVersionRequest(), "k");
        assertEquals("9012", id);
        verify(ruleMapper, never()).selectById(any());
        verify(ruleMapper, never()).insert(any(ExpenseAllocationRule.class));
    }

    // ------------------------------------------------------------ 试算

    @Test
    void preview_equalSplitsRatioWithRemainderOnLastLineAndAmountTail() {
        when(ruleMapper.selectById(5001L)).thenReturn(rule(5001L, 1L, "ACTIVE", 1));
        ExpenseAllocationRulePreviewRequest request = previewRequest("100",
                List.of(item(1L, null, null), item(2L, null, null), item(3L, null, null)));
        ExpenseAllocationRulePreviewVO vo = service.preview(1L, 5001L, request);
        assertEquals("EQUAL", vo.getRuleType());
        assertEquals("5001", vo.getRuleId());
        assertEquals("RULE-001", vo.getRuleCode());
        assertEquals(1, vo.getRuleVersion());
        assertEquals(3, vo.getItemCount());
        assertEquals("1.00000000", vo.getRatioTotal());
        assertEquals("100.000000", vo.getAmountTotal());
        List<ExpenseAllocationPreviewLineVO> lines = vo.getLines();
        assertEquals(3, lines.size());
        assertEquals("0.33333333", lines.get(0).getRatio());
        assertEquals("0.33333333", lines.get(1).getRatio());
        assertEquals("0.33333334", lines.get(2).getRatio());
        assertEquals("33.333333", lines.get(0).getAllocatedAmount());
        assertEquals("33.333333", lines.get(1).getAllocatedAmount());
        assertEquals("33.333334", lines.get(2).getAllocatedAmount());
        assertEquals(1, lines.get(0).getLineNo());
        assertEquals(3, lines.get(2).getLineNo());
        assertEquals("CC01", lines.get(0).getTargetCostCenter());
    }

    @Test
    void preview_quantityWeightedByBasisValue() {
        when(ruleMapper.selectById(5001L)).thenReturn(rule(5001L, 1L, "ACTIVE", 1));
        ExpenseAllocationRule rule = rule(5001L, 1L, "ACTIVE", 1);
        rule.setRuleType("QUANTITY");
        when(ruleMapper.selectById(5001L)).thenReturn(rule);
        ExpenseAllocationRulePreviewRequest request = previewRequest("100",
                List.of(item(1L, null, "1"), item(2L, null, "3")));
        ExpenseAllocationRulePreviewVO vo = service.preview(1L, 5001L, request);
        assertEquals("0.25000000", vo.getLines().get(0).getRatio());
        assertEquals("0.75000000", vo.getLines().get(1).getRatio());
        assertEquals("25.000000", vo.getLines().get(0).getAllocatedAmount());
        assertEquals("75.000000", vo.getLines().get(1).getAllocatedAmount());
        assertEquals("1.00000000", vo.getRatioTotal());
        assertEquals("100.000000", vo.getAmountTotal());
    }

    @Test
    void preview_headcountRequiresPositiveBasis() {
        ExpenseAllocationRule rule = rule(5001L, 1L, "ACTIVE", 1);
        rule.setRuleType("HEADCOUNT");
        when(ruleMapper.selectById(5001L)).thenReturn(rule);
        ExpenseAllocationRulePreviewRequest request = previewRequest("100",
                List.of(item(1L, null, "0"), item(2L, null, "2")));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.preview(1L, 5001L, request));
        assertEquals("按数量/人数分摊时每个目标行必须提供大于 0 的分摊依据数值", ex.getMessage());
    }

    @Test
    void preview_fixedRatioSumMustEqualOne() {
        ExpenseAllocationRule rule = rule(5001L, 1L, "ACTIVE", 1);
        rule.setRuleType("FIXED_RATIO");
        when(ruleMapper.selectById(5001L)).thenReturn(rule);
        ExpenseAllocationRulePreviewRequest request = previewRequest("100",
                List.of(item(1L, "0.4", null), item(2L, "0.5", null)));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.preview(1L, 5001L, request));
        assertTrue(ex.getMessage().contains("分摊比例合计必须等于 1，当前合计：0.9"));
    }

    @Test
    void preview_fixedRatioFallsBackToRuleConfigRatiosAndHandlesTail() {
        ExpenseAllocationRule rule = rule(5001L, 1L, "ACTIVE", 1);
        rule.setRuleType("FIXED_RATIO");
        rule.setRuleConfig("{\"ratios\":[0.3,0.7]}");
        when(ruleMapper.selectById(5001L)).thenReturn(rule);
        ExpenseAllocationRulePreviewRequest request = previewRequest("10.000001",
                List.of(item(1L, null, null), item(2L, null, null)));
        ExpenseAllocationRulePreviewVO vo = service.preview(1L, 5001L, request);
        // 10.000001 * 0.3 = 3.0000003 -> HALF_UP 3.000000；最后一行吸收尾差 7.000001
        assertEquals("3.000000", vo.getLines().get(0).getAllocatedAmount());
        assertEquals("7.000001", vo.getLines().get(1).getAllocatedAmount());
        assertEquals("10.000001", vo.getAmountTotal());
    }

    @Test
    void preview_customWithoutRatioOrConfigRejected() {
        ExpenseAllocationRule rule = rule(5001L, 1L, "ACTIVE", 1);
        rule.setRuleType("CUSTOM");
        rule.setRuleConfig(null);
        when(ruleMapper.selectById(5001L)).thenReturn(rule);
        ExpenseAllocationRulePreviewRequest request = previewRequest("100",
                List.of(item(1L, null, null)));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.preview(1L, 5001L, request));
        assertEquals("固定比例分摊必须为每个目标行提供分摊比例", ex.getMessage());
    }

    @Test
    void preview_zeroAmountLineRejected() {
        when(ruleMapper.selectById(5001L)).thenReturn(rule(5001L, 1L, "ACTIVE", 1));
        ExpenseAllocationRulePreviewRequest request = previewRequest("0.000001",
                List.of(item(1L, null, null), item(2L, null, null)));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.preview(1L, 5001L, request));
        assertTrue(ex.getMessage().contains("第 2 行分摊金额必须大于 0"));
    }

    @Test
    void preview_emptyItemsRejected() {
        when(ruleMapper.selectById(5001L)).thenReturn(rule(5001L, 1L, "ACTIVE", 1));
        ExpenseAllocationRulePreviewRequest request = previewRequest("100", List.of());
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.preview(1L, 5001L, request));
        assertEquals("分摊目标行不能为空", ex.getMessage());
    }

    @Test
    void preview_tooManyItemsRejected() {
        when(ruleMapper.selectById(5001L)).thenReturn(rule(5001L, 1L, "ACTIVE", 1));
        List<ExpenseAllocationPreviewItem> items = new ArrayList<>();
        for (int i = 0; i < 201; i++) {
            items.add(item(1L, null, null));
        }
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.preview(1L, 5001L, previewRequest("100", items)));
        assertEquals("分摊目标行过多，最多 200 行", ex.getMessage());
    }

    @Test
    void preview_missingRuleRejected() {
        when(ruleMapper.selectById(5001L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.preview(1L, 5001L,
                        previewRequest("100", List.of(item(1L, null, null)))));
        assertEquals("费用分摊规则不存在或无权访问", ex.getMessage());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_mapsRecordsToVoAndDefaultsPaging() {
        Page<ExpenseAllocationRule> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(rule(5001L, 1L, "ACTIVE", 1)));
        when(ruleMapper.selectPage(any(), any())).thenReturn(page);
        ExpenseAllocationRuleQuery query = new ExpenseAllocationRuleQuery();
        query.setCompanyId(1L);
        query.setRuleType("equal");
        query.setRuleStatus("active");
        query.setKeyword("RULE");
        var result = service.page(query);
        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        ExpenseAllocationRuleVO vo = result.getRecords().get(0);
        assertEquals("5001", vo.getId());
        assertEquals("RULE-001", vo.getRuleCode());
        assertEquals("ACTIVE", vo.getRuleStatus());
    }

    @Test
    void page_returnsEmptyWhenMapperReturnsNull() {
        when(ruleMapper.selectPage(any(), any())).thenReturn(null);
        ExpenseAllocationRuleQuery query = new ExpenseAllocationRuleQuery();
        query.setCompanyId(1L);
        var result = service.page(query);
        assertEquals(0L, result.getTotal());
        assertTrue(result.getRecords().isEmpty());
    }

    @Test
    void detail_companyIsolationRejected() {
        when(ruleMapper.selectById(5001L)).thenReturn(rule(5001L, 2L, "ACTIVE", 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 5001L));
        assertEquals("费用分摊规则不存在或无权访问", ex.getMessage());
    }

    @Test
    void detail_returnsMappedVo() {
        when(ruleMapper.selectById(5001L)).thenReturn(rule(5001L, 1L, "ACTIVE", 1));
        ExpenseAllocationRuleVO vo = service.detail(1L, 5001L);
        assertEquals("5001", vo.getId());
        assertEquals("RULE-001", vo.getRuleCode());
        assertEquals("2026-01-01", vo.getEffectiveFrom());
        assertEquals("9", vo.getCreatedBy());
    }
}
