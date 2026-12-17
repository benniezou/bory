package com.bory.gad.resource.category;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.category.constants.ResourceRuleConstants;
import com.bory.gad.resource.category.domain.ResourceCategory;
import com.bory.gad.resource.category.domain.ResourceCategoryRule;
import com.bory.gad.resource.category.domain.ResourceCategoryRuleHistory;
import com.bory.gad.resource.category.dto.ResourceCategoryRuleUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.mapper.ResourceCategoryMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryRuleHistoryMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryRuleMapper;
import com.bory.gad.resource.category.service.impl.ResourceCategoryRuleServiceImpl;
import com.bory.gad.resource.category.service.impl.ResourceCategoryRuleTxService;
import com.bory.gad.resource.category.vo.ResourceCategoryRuleHistoryVO;
import com.bory.gad.resource.category.vo.ResourceCategoryRuleVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 分类业务规则守卫：规则配置 JSON 校验、范围/公司解析、同分类编码唯一、启用不可改、
 * 状态机与审核信息写入历史、幂等重放、VO 与历史装配。
 */
class ResourceCategoryRuleGuardTest extends ResourceCategoryGuardTestBase {

    private ResourceCategoryRuleTxService txService;

    private ResourceCategoryRuleMapper ruleMapper;

    private ResourceCategoryRuleHistoryMapper historyMapper;

    private ResourceCategoryMapper categoryMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceCategoryRuleServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceCategoryRuleTxService.class);
        ruleMapper = mock(ResourceCategoryRuleMapper.class);
        historyMapper = mock(ResourceCategoryRuleHistoryMapper.class);
        categoryMapper = mock(ResourceCategoryMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceCategoryRuleServiceImpl(txService, ruleMapper, historyMapper, categoryMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private ResourceCategory category(long id, Long companyId) {
        ResourceCategory category = new ResourceCategory();
        category.setId(id);
        category.setCategoryCode("CAT-" + id);
        category.setCategoryName("分类" + id);
        category.setScopeType(companyId == null ? "GROUP" : "COMPANY");
        category.setCompanyId(companyId);
        category.setStatus("ACTIVE");
        category.setVersionNo(1);
        return category;
    }

    private ResourceCategoryRule rule(long id, long categoryId, Long companyId, String status, int versionNo) {
        ResourceCategoryRule rule = new ResourceCategoryRule();
        rule.setId(id);
        rule.setCategoryId(categoryId);
        rule.setRuleType(ResourceRuleConstants.RULE_TYPE_ALLOCATION);
        rule.setRuleCode("RULE-" + id);
        rule.setRuleName("规则" + id);
        rule.setScopeType(companyId == null ? "GROUP" : "COMPANY");
        rule.setCompanyId(companyId);
        rule.setPriorityLevel(ResourceRuleConstants.DEFAULT_PRIORITY);
        rule.setRuleConfig("{\"limit\":1}");
        rule.setVersionNo(versionNo);
        rule.setStatus(status);
        return rule;
    }

    private ResourceCategoryRuleUpsertRequest createRequest(long categoryId) {
        ResourceCategoryRuleUpsertRequest request = new ResourceCategoryRuleUpsertRequest();
        request.setCategoryId(categoryId);
        request.setRuleType("allocation");
        request.setRuleCode("ALLOC_LIMIT");
        request.setRuleName("领用上限");
        request.setRuleConfig("{\"max\":1}");
        return request;
    }

    private ResourceStatusRequest statusRequest(String target, String reason) {
        ResourceStatusRequest request = new ResourceStatusRequest();
        request.setTargetStatus(target);
        request.setChangeReason(reason);
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void create_rejectsInvalidRuleType() {
        ResourceCategoryRuleUpsertRequest request = createRequest(5L);
        request.setRuleType("BAD");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("规则类型不正确：BAD"));
    }

    @Test
    void create_rejectsMissingRuleConfig() {
        ResourceCategoryRuleUpsertRequest request = createRequest(5L);
        request.setRuleConfig("   ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("规则配置不能为空"));
    }

    @Test
    void create_rejectsInvalidRuleConfigJson() {
        ResourceCategoryRuleUpsertRequest request = createRequest(5L);
        request.setRuleConfig("{bad");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("规则配置必须是合法的 JSON"));
    }

    @Test
    void create_rejectsInvalidRuleScopeType() {
        ResourceCategoryRuleUpsertRequest request = createRequest(5L);
        request.setScopeType("REGION");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("规则适用范围不正确：REGION"));
    }

    @Test
    void create_rejectsReversedEffectiveRange() {
        ResourceCategoryRuleUpsertRequest request = createRequest(5L);
        request.setEffectiveFrom(LocalDateTime.of(2026, 5, 1, 0, 0));
        request.setEffectiveTo(LocalDateTime.of(2026, 4, 1, 0, 0));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("生效时间不能晚于失效时间"));
    }

    @Test
    void create_rejectsMissingCategory() {
        when(categoryMapper.selectById(5L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(5L), "k"));

        assertTrue(ex.getMessage().contains("资源分类不存在"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsCompanyScopeWithoutCompanyId() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        ResourceCategoryRuleUpsertRequest request = createRequest(5L);
        request.setScopeType("COMPANY");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("公司级规则必须指定公司ID"));
    }

    @Test
    void create_rejectsDuplicateRuleCodeInCategory() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        when(ruleMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(5L), "k"));

        assertTrue(ex.getMessage().contains("同一分类下规则编码已存在"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_buildsDraftRuleAndHistoryAndDelegates() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        when(ruleMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(), any(), eq(operator), eq("k"), anyString())).thenReturn(44L);

        String result = service.create(createRequest(5L), "k");

        assertEquals("44", result);
        ArgumentCaptor<ResourceCategoryRule> ruleCaptor = ArgumentCaptor.forClass(ResourceCategoryRule.class);
        ArgumentCaptor<ResourceCategoryRuleHistory> historyCaptor =
                ArgumentCaptor.forClass(ResourceCategoryRuleHistory.class);
        verify(txService).create(ruleCaptor.capture(), historyCaptor.capture(), eq(operator), eq("k"), anyString());

        ResourceCategoryRule saved = ruleCaptor.getValue();
        assertEquals(5L, saved.getCategoryId());
        assertEquals(ResourceRuleConstants.RULE_TYPE_ALLOCATION, saved.getRuleType());
        assertEquals("ALLOC_LIMIT", saved.getRuleCode());
        assertEquals("领用上限", saved.getRuleName());
        assertEquals(ResourceRuleConstants.SCOPE_GROUP, saved.getScopeType());
        assertNull(saved.getCompanyId());
        assertEquals(ResourceRuleConstants.DEFAULT_PRIORITY, saved.getPriorityLevel());
        assertEquals("{\"max\":1}", saved.getRuleConfig());
        assertEquals(1, saved.getVersionNo());
        assertEquals(ResourceRuleConstants.STATUS_DRAFT, saved.getStatus());
        assertEquals(2L, saved.getCreatedBy());
        assertEquals(2L, saved.getUpdatedBy());

        ResourceCategoryRuleHistory history = historyCaptor.getValue();
        assertEquals(5L, history.getCategoryId());
        assertEquals(1, history.getVersionNo());
        assertNull(history.getBeforeConfig());
        assertEquals("{\"max\":1}", history.getAfterConfig());
        assertEquals("创建规则", history.getChangeReason());
        assertNull(history.getReviewerId());
        assertNull(history.getReviewResult());
    }

    @Test
    void create_categoryScopeDerivesRuleCompanyFromCategory() {
        when(categoryMapper.selectById(6L)).thenReturn(category(6L, 2L));
        when(ruleMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(), any(), eq(operator), eq("k"), anyString())).thenReturn(45L);
        ResourceCategoryRuleUpsertRequest request = createRequest(6L);
        request.setScopeType("CATEGORY");

        assertEquals("45", service.create(request, "k"));

        verify(companyScopeResolver).assertWritable(2L, 2L);
        ArgumentCaptor<ResourceCategoryRule> ruleCaptor = ArgumentCaptor.forClass(ResourceCategoryRule.class);
        verify(txService).create(ruleCaptor.capture(), any(), eq(operator), eq("k"), anyString());
        assertEquals(ResourceRuleConstants.SCOPE_CATEGORY, ruleCaptor.getValue().getScopeType());
        assertEquals(2L, ruleCaptor.getValue().getCompanyId());
    }

    @Test
    void create_companyRuleChecksWritableAndMismatch() {
        when(categoryMapper.selectById(7L)).thenReturn(category(7L, 2L));
        when(ruleMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(), any(), eq(operator), eq("k"), anyString())).thenReturn(46L);
        ResourceCategoryRuleUpsertRequest request = createRequest(7L);
        request.setScopeType("COMPANY");
        request.setCompanyId(3L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("规则所属公司与分类所属公司不一致"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_replaysIdempotentResultBeforeCategoryLookup() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(71L);

        assertEquals("71", service.create(createRequest(5L), "k"));
        verify(categoryMapper, never()).selectById(any());
        verify(ruleMapper, never()).selectCount(any());
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsMissingChangeReason() {
        ResourceCategoryRuleUpsertRequest request = createRequest(5L);
        request.setId(10L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("变更原因不能为空"));
    }

    @Test
    void update_rejectsChangingCategory() {
        ResourceCategoryRule current = rule(10L, 5L, null, ResourceRuleConstants.STATUS_DRAFT, 1);
        when(ruleMapper.selectById(10L)).thenReturn(current);
        ResourceCategoryRuleUpsertRequest request = createRequest(99L);
        request.setId(10L);
        request.setChangeReason("调整配置");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("规则所属分类不允许修改"));
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsActiveRule() {
        ResourceCategoryRule current = rule(10L, 5L, null, ResourceRuleConstants.STATUS_ACTIVE, 2);
        when(ruleMapper.selectById(10L)).thenReturn(current);
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        ResourceCategoryRuleUpsertRequest request = createRequest(5L);
        request.setId(10L);
        request.setChangeReason("调整配置");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("启用规则不可直接修改，请停用后修改"));
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsDuplicateRuleCode() {
        ResourceCategoryRule current = rule(10L, 5L, null, ResourceRuleConstants.STATUS_DRAFT, 1);
        when(ruleMapper.selectById(10L)).thenReturn(current);
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        when(ruleMapper.selectCount(any())).thenReturn(1L);
        ResourceCategoryRuleUpsertRequest request = createRequest(5L);
        request.setId(10L);
        request.setChangeReason("调整配置");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("同一分类下规则编码已存在"));
    }

    @Test
    void update_incrementsVersionAndWritesHistory() {
        ResourceCategoryRule current = rule(10L, 5L, null, ResourceRuleConstants.STATUS_DRAFT, 2);
        when(ruleMapper.selectById(10L)).thenReturn(current);
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        when(ruleMapper.selectCount(any())).thenReturn(0L);
        ResourceCategoryRuleUpsertRequest request = createRequest(5L);
        request.setId(10L);
        request.setRuleCode("ALLOC_LIMIT_V2");
        request.setRuleName("领用上限V2");
        request.setRuleConfig("{\"max\":5}");
        request.setChangeReason("调整上限");
        request.setImpactSnapshot("{\"affected\":0}");

        service.update(request, "k");

        ArgumentCaptor<ResourceCategoryRule> patchCaptor = ArgumentCaptor.forClass(ResourceCategoryRule.class);
        ArgumentCaptor<ResourceCategoryRuleHistory> historyCaptor =
                ArgumentCaptor.forClass(ResourceCategoryRuleHistory.class);
        verify(txService).update(eq(current), patchCaptor.capture(), historyCaptor.capture(),
                eq(operator), eq("k"), anyString());
        ResourceCategoryRule patch = patchCaptor.getValue();
        assertEquals(10L, patch.getId());
        assertEquals(5L, patch.getCategoryId());
        assertEquals("ALLOC_LIMIT_V2", patch.getRuleCode());
        assertEquals("领用上限V2", patch.getRuleName());
        assertEquals("{\"max\":5}", patch.getRuleConfig());
        assertEquals(3, patch.getVersionNo());
        assertEquals(ResourceRuleConstants.STATUS_DRAFT, patch.getStatus());
        assertEquals(2L, patch.getUpdatedBy());

        ResourceCategoryRuleHistory history = historyCaptor.getValue();
        assertEquals(5L, history.getCategoryId());
        assertEquals(3, history.getVersionNo());
        assertEquals("{\"limit\":1}", history.getBeforeConfig());
        assertEquals("{\"max\":5}", history.getAfterConfig());
        assertEquals("{\"affected\":0}", history.getImpactSnapshot());
        assertEquals("调整上限", history.getChangeReason());
        assertNull(history.getReviewerId());
        assertNull(history.getReviewedAt());
        assertNull(history.getReviewResult());
    }

    @Test
    void update_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1L);
        ResourceCategoryRuleUpsertRequest request = createRequest(5L);
        request.setId(10L);
        request.setChangeReason("调整配置");

        service.update(request, "k");

        verify(ruleMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 状态流转

    @Test
    void changeStatus_requiresChangeReason() {
        ResourceStatusRequest request = statusRequest("ACTIVE", "   ");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(10L, request, "k"));

        assertTrue(ex.getMessage().contains("变更原因不能为空"));
    }

    @Test
    void changeStatus_rejectsSameStatus() {
        ResourceCategoryRule current = rule(20L, 5L, null, ResourceRuleConstants.STATUS_ACTIVE, 2);
        when(ruleMapper.selectById(20L)).thenReturn(current);
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(20L, statusRequest("ACTIVE", "重复启用"), "k"));

        assertTrue(ex.getMessage().contains("规则状态不能从 ACTIVE 变更为 ACTIVE"));
    }

    @Test
    void changeStatus_rejectsIllegalTransition() {
        ResourceCategoryRule current = rule(20L, 5L, null, ResourceRuleConstants.STATUS_DRAFT, 1);
        when(ruleMapper.selectById(20L)).thenReturn(current);
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(20L, statusRequest("DISABLED", "直接停用"), "k"));

        assertTrue(ex.getMessage().contains("规则状态不允许从 DRAFT 变更为 DISABLED"));
        verify(txService, never()).transition(any(), any(), any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void changeStatus_activatesDraftAndRecordsApprovedReview() {
        ResourceCategoryRule current = rule(21L, 5L, null, ResourceRuleConstants.STATUS_DRAFT, 1);
        when(ruleMapper.selectById(21L)).thenReturn(current);
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        ResourceStatusRequest request = statusRequest("ACTIVE", "启用规则");
        request.setImpactSnapshot("{\"impact\":0}");

        service.changeStatus(21L, request, "k");

        ArgumentCaptor<ResourceCategoryRule> patchCaptor = ArgumentCaptor.forClass(ResourceCategoryRule.class);
        ArgumentCaptor<ResourceCategoryRuleHistory> historyCaptor =
                ArgumentCaptor.forClass(ResourceCategoryRuleHistory.class);
        verify(txService).transition(eq(current), patchCaptor.capture(), historyCaptor.capture(),
                eq(ResourceRuleConstants.ACTION_ACTIVATE), eq(operator), eq("k"), anyString());
        assertEquals(ResourceRuleConstants.STATUS_ACTIVE, patchCaptor.getValue().getStatus());
        assertEquals(2, patchCaptor.getValue().getVersionNo());
        assertEquals(2L, patchCaptor.getValue().getUpdatedBy());

        ResourceCategoryRuleHistory history = historyCaptor.getValue();
        assertEquals(2, history.getVersionNo());
        assertEquals("{\"limit\":1}", history.getBeforeConfig());
        assertEquals("{\"limit\":1}", history.getAfterConfig());
        assertEquals("{\"impact\":0}", history.getImpactSnapshot());
        assertEquals("启用规则", history.getChangeReason());
        assertEquals(2L, history.getReviewerId());
        assertNotNull(history.getReviewedAt());
        assertEquals(ResourceRuleConstants.REVIEW_APPROVED, history.getReviewResult());
    }

    @Test
    void changeStatus_disablesActiveLeavesReviewFieldsNull() {
        ResourceCategoryRule current = rule(22L, 5L, null, ResourceRuleConstants.STATUS_ACTIVE, 2);
        when(ruleMapper.selectById(22L)).thenReturn(current);
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));

        service.changeStatus(22L, statusRequest("DISABLED", "停用规则"), "k");

        ArgumentCaptor<ResourceCategoryRuleHistory> historyCaptor =
                ArgumentCaptor.forClass(ResourceCategoryRuleHistory.class);
        verify(txService).transition(eq(current), any(), historyCaptor.capture(),
                eq(ResourceRuleConstants.ACTION_DISABLE), eq(operator), eq("k"), anyString());
        ResourceCategoryRuleHistory history = historyCaptor.getValue();
        assertEquals(3, history.getVersionNo());
        assertNull(history.getReviewerId());
        assertNull(history.getReviewedAt());
        assertNull(history.getReviewResult());
        assertEquals("停用规则", history.getChangeReason());
    }

    @Test
    void changeStatus_reactivatesDisabledAndRecordsApprovedReview() {
        ResourceCategoryRule current = rule(23L, 6L, 2L, ResourceRuleConstants.STATUS_DISABLED, 3);
        when(ruleMapper.selectById(23L)).thenReturn(current);
        when(categoryMapper.selectById(6L)).thenReturn(category(6L, 2L));

        service.changeStatus(23L, statusRequest("ACTIVE", "重新启用"), "k");

        verify(companyScopeResolver, org.mockito.Mockito.times(2)).assertWritable(2L, 2L);
        ArgumentCaptor<ResourceCategoryRuleHistory> historyCaptor =
                ArgumentCaptor.forClass(ResourceCategoryRuleHistory.class);
        verify(txService).transition(eq(current), any(), historyCaptor.capture(),
                eq(ResourceRuleConstants.ACTION_REACTIVATE), eq(operator), eq("k"), anyString());
        assertEquals(ResourceRuleConstants.REVIEW_APPROVED, historyCaptor.getValue().getReviewResult());
    }

    @Test
    void changeStatus_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1L);

        service.changeStatus(23L, statusRequest("ACTIVE", "启用"), "k");

        verify(ruleMapper, never()).selectById(any());
        verify(txService, never()).transition(any(), any(), any(), anyString(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 查询与历史

    @Test
    void page_rejectsNullQuery() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(ex.getMessage().contains("查询条件不能为空"));
    }

    @Test
    void detail_rejectsMissingRule() {
        when(ruleMapper.selectById(40L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(40L));

        assertTrue(ex.getMessage().contains("分类业务规则不存在或无权访问"));
    }

    @Test
    void detail_mapsRuleFields() {
        ResourceCategoryRule current = rule(41L, 5L, 2L, ResourceRuleConstants.STATUS_ACTIVE, 2);
        current.setScopeType(ResourceRuleConstants.SCOPE_COMPANY);
        current.setEffectiveFrom(LocalDateTime.of(2026, 1, 1, 0, 0, 0));
        current.setEffectiveTo(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        current.setCreatedBy(9L);
        current.setCreatedAt(LocalDateTime.of(2026, 1, 1, 8, 0, 0));
        when(ruleMapper.selectById(41L)).thenReturn(current);

        ResourceCategoryRuleVO vo = service.detail(41L);

        assertEquals("41", vo.getId());
        assertEquals("5", vo.getCategoryId());
        assertEquals(ResourceRuleConstants.RULE_TYPE_ALLOCATION, vo.getRuleType());
        assertEquals("RULE-41", vo.getRuleCode());
        assertEquals("规则41", vo.getRuleName());
        assertEquals(ResourceRuleConstants.SCOPE_COMPANY, vo.getScopeType());
        assertEquals("2", vo.getCompanyId());
        assertEquals("{\"limit\":1}", vo.getRuleConfig());
        assertEquals(2, vo.getVersionNo());
        assertEquals("2026-01-01 00:00:00", vo.getEffectiveFrom());
        assertEquals("2026-12-31 23:59:59", vo.getEffectiveTo());
        assertEquals("9", vo.getCreatedBy());
        assertEquals("2026-01-01 08:00:00", vo.getCreatedAt());
        assertEquals(ResourceRuleConstants.STATUS_ACTIVE, vo.getStatus());
    }

    @Test
    void history_rejectsMissingRule() {
        when(ruleMapper.selectById(42L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.history(42L));

        assertTrue(ex.getMessage().contains("分类业务规则不存在或无权访问"));
    }

    @Test
    void history_mapsRowsAndHandlesNull() {
        ResourceCategoryRule current = rule(43L, 5L, null, ResourceRuleConstants.STATUS_ACTIVE, 2);
        ResourceCategoryRuleHistory history = new ResourceCategoryRuleHistory();
        history.setId(501L);
        history.setRuleId(43L);
        history.setCategoryId(5L);
        history.setVersionNo(2);
        history.setBeforeConfig("{\"limit\":1}");
        history.setAfterConfig("{\"limit\":2}");
        history.setChangeReason("调整上限");
        history.setOperatorId(2L);
        history.setOperatedAt(LocalDateTime.of(2026, 2, 2, 10, 0, 0));
        history.setReviewerId(7L);
        history.setReviewedAt(LocalDateTime.of(2026, 2, 2, 11, 0, 0));
        history.setReviewResult(ResourceRuleConstants.REVIEW_APPROVED);
        history.setReviewComment("同意");
        history.setCreatedAt(LocalDateTime.of(2026, 2, 2, 10, 0, 0));
        when(ruleMapper.selectById(43L)).thenReturn(current);
        when(historyMapper.selectList(any())).thenReturn(List.of(history));

        List<ResourceCategoryRuleHistoryVO> rows = service.history(43L);

        assertEquals(1, rows.size());
        ResourceCategoryRuleHistoryVO vo = rows.get(0);
        assertEquals("501", vo.getId());
        assertEquals("43", vo.getRuleId());
        assertEquals("5", vo.getCategoryId());
        assertEquals(2, vo.getVersionNo());
        assertEquals("{\"limit\":1}", vo.getBeforeConfig());
        assertEquals("{\"limit\":2}", vo.getAfterConfig());
        assertEquals("调整上限", vo.getChangeReason());
        assertEquals("2", vo.getOperatorId());
        assertEquals("2026-02-02 10:00:00", vo.getOperatedAt());
        assertEquals("7", vo.getReviewerId());
        assertEquals("2026-02-02 11:00:00", vo.getReviewedAt());
        assertEquals(ResourceRuleConstants.REVIEW_APPROVED, vo.getReviewResult());
        assertEquals("同意", vo.getReviewComment());

        when(historyMapper.selectList(any())).thenReturn(null);
        assertTrue(service.history(43L).isEmpty());
    }
}
