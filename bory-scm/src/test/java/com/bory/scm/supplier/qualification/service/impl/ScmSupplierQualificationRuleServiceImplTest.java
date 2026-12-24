package com.bory.scm.supplier.qualification.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.dao.DuplicateKeyException;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.domain.ScmSupplierCategory;
import com.bory.scm.supplier.master.mapper.ScmSupplierCategoryMapper;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationRule;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationRuleScope;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationType;
import com.bory.scm.supplier.qualification.dto.ScmSupplierQualificationDtos.RuleQuery;
import com.bory.scm.supplier.qualification.dto.ScmSupplierQualificationDtos.RuleSaveRequest;
import com.bory.scm.supplier.qualification.dto.ScmSupplierQualificationDtos.RuleScopeInput;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationRuleMapper;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationRuleScopeMapper;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationTypeMapper;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs.RuleDetailVO;

class ScmSupplierQualificationRuleServiceImplTest
{
    private ScmSupplierQualificationRuleMapper ruleMapper;
    private ScmSupplierQualificationRuleScopeMapper scopeMapper;
    private ScmSupplierQualificationTypeMapper typeMapper;
    private ScmSupplierCategoryMapper categoryMapper;
    private ScmSupplierQualificationRuleServiceImpl service;
    private LocalDateTime now;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ScmSupplierQualificationRule.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierQualificationRuleScope.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierQualificationType.class);
        ruleMapper = mock(ScmSupplierQualificationRuleMapper.class);
        scopeMapper = mock(ScmSupplierQualificationRuleScopeMapper.class);
        typeMapper = mock(ScmSupplierQualificationTypeMapper.class);
        categoryMapper = mock(ScmSupplierCategoryMapper.class);
        now = LocalDateTime.now().withNano(0);
        when(typeMapper.selectBatchIds(anyCollection())).thenReturn(List.of(
                qualificationType(1L, "SUPPLIER", "ACTIVE", 30, "WARNING_ONLY")));
        when(categoryMapper.selectBatchIds(anyCollection())).thenReturn(List.of(
                category(11L, "SUBJECT_NATURE", "ACTIVE"),
                category(12L, "BUSINESS_SCOPE", "INACTIVE")));
        service = new ScmSupplierQualificationRuleServiceImpl(ruleMapper, scopeMapper, typeMapper, categoryMapper);
    }

    @Test
    void createNormalizesRuleAndAppliesTypeScopeDefaults()
    {
        when(ruleMapper.insert(any(ScmSupplierQualificationRule.class))).thenReturn(1);
        when(scopeMapper.insert(any(ScmSupplierQualificationRuleScope.class))).thenReturn(1);

        RuleDetailVO detail = service.create(new RuleSaveRequest(" rule_ql ", " 资质规则 ",
                now.minusHours(1), now.plusDays(30), null, " 说明 ",
                List.of(scope(" subject_nature ", 11L, " wholesale ", 77L, "high",
                        1L, "supplier", null, null, null, null))), 99L);

        ArgumentCaptor<ScmSupplierQualificationRule> ruleCap =
                ArgumentCaptor.forClass(ScmSupplierQualificationRule.class);
        ArgumentCaptor<ScmSupplierQualificationRuleScope> scopeCap =
                ArgumentCaptor.forClass(ScmSupplierQualificationRuleScope.class);
        verify(ruleMapper).insert(ruleCap.capture());
        verify(scopeMapper).insert(scopeCap.capture());
        ScmSupplierQualificationRule rule = ruleCap.getValue();
        ScmSupplierQualificationRuleScope scope = scopeCap.getValue();

        assertNotNull(rule.getId());
        assertEquals("RULE_QL", rule.getRuleCode());
        assertEquals("资质规则", rule.getRuleName());
        assertEquals(1, rule.getVersionNo());
        assertEquals("DRAFT", rule.getRuleStatus());
        assertEquals(100, rule.getPriority());
        assertEquals("说明", rule.getDescription());
        assertEquals(99L, rule.getCreatedBy());
        assertNotNull(rule.getCreatedAt());
        assertEquals(rule.getId(), scope.getRuleId());
        assertEquals("SUBJECT_NATURE", scope.getCategoryDimension());
        assertEquals(11L, scope.getCategoryId());
        assertEquals("WHOLESALE", scope.getBusinessScopeCode());
        assertEquals(77L, scope.getMaterialCategoryId());
        assertEquals("HIGH", scope.getRiskLevel());
        assertEquals(1L, scope.getQualificationTypeId());
        assertEquals("SUPPLIER", scope.getOwnerType());
        assertEquals(1, scope.getRequiredFlag());
        assertEquals(30, scope.getWarningDays());
        assertEquals("WARNING_ONLY", scope.getExpiryAction());
        assertEquals(0, scope.getIsExclude());
        assertNotNull(scope.getId());
        assertNotNull(scope.getCreatedAt());
        assertEquals("DRAFT", detail.rule().ruleStatus());
        assertEquals(1, detail.scopes().size());
        assertEquals("HIGH", detail.scopes().get(0).riskLevel());
    }

    @Test
    void createUsesExplicitScopeValuesAndIncrementsVersion()
    {
        when(ruleMapper.selectMaxVersionNoByRuleCode("RULE_QL")).thenReturn(2);
        when(ruleMapper.insert(any(ScmSupplierQualificationRule.class))).thenReturn(1);
        when(scopeMapper.insert(any(ScmSupplierQualificationRuleScope.class))).thenReturn(1);

        RuleDetailVO detail = service.create(new RuleSaveRequest("RULE_QL", "资质规则",
                now, null, 20, null,
                List.of(scope(null, null, null, null, "critical", 1L, "SUPPLIER",
                        0, 10, "REQUIRE_REVIEW", 1))), 99L);

        assertEquals(3, detail.rule().versionNo());
        assertEquals(20, detail.rule().priority());
        assertEquals(0, detail.scopes().get(0).requiredFlag());
        assertEquals(10, detail.scopes().get(0).warningDays());
        assertEquals("REQUIRE_REVIEW", detail.scopes().get(0).expiryAction());
        assertEquals(1, detail.scopes().get(0).isExclude());
    }

    @Test
    void createRejectsInvalidRuleFields()
    {
        RuleSaveRequest valid = validRequest("RULE_QL");
        assertEquals("资质规则不能为空", assertThrows(ServiceException.class,
                () -> service.create(null, 99L)).getMessage());
        assertEquals("资质规则创建人不能为空", assertThrows(ServiceException.class,
                () -> service.create(valid, null)).getMessage());
        assertEquals("规则编码不能为空", assertThrows(ServiceException.class,
                () -> service.create(new RuleSaveRequest(" ", "规则", now, null, 100, null,
                        valid.scopes()), 99L)).getMessage());
        assertEquals("规则名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(new RuleSaveRequest("RULE", " ", now, null, 100, null,
                        valid.scopes()), 99L)).getMessage());
        assertEquals("生效时间不能为空", assertThrows(ServiceException.class,
                () -> service.create(new RuleSaveRequest("RULE", "规则", null, null, 100, null,
                        valid.scopes()), 99L)).getMessage());
        assertEquals("失效时间必须晚于生效时间", assertThrows(ServiceException.class,
                () -> service.create(new RuleSaveRequest("RULE", "规则", now, now, 100, null,
                        valid.scopes()), 99L)).getMessage());
        assertEquals("优先级不能小于0", assertThrows(ServiceException.class,
                () -> service.create(new RuleSaveRequest("RULE", "规则", now, null, -1, null,
                        valid.scopes()), 99L)).getMessage());
        assertEquals("资质规则适用范围不能为空", assertThrows(ServiceException.class,
                () -> service.create(new RuleSaveRequest("RULE", "规则", now, null, 100, null,
                        List.of()), 99L)).getMessage());
        verify(ruleMapper, never()).insert(any(ScmSupplierQualificationRule.class));
    }

    @Test
    void createRejectsInvalidScopeQualificationTypeAndCategory()
    {
        assertEquals("资质类型ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(validRequestWithScopes(List.of(scope(null, null, null, null, null,
                        null, "SUPPLIER", 1, 30, "WARNING_ONLY", 0))), 99L)).getMessage());

        when(typeMapper.selectBatchIds(anyCollection())).thenReturn(List.of());
        assertEquals("资质类型不存在：1", assertThrows(ServiceException.class,
                () -> service.create(validRequest("RULE_QL"), 99L)).getMessage());

        when(typeMapper.selectBatchIds(anyCollection())).thenReturn(List.of(
                qualificationType(1L, "SOURCE", "ACTIVE", 30, "WARNING_ONLY")));
        assertEquals("资质类型归属主体类型不匹配：1", assertThrows(ServiceException.class,
                () -> service.create(validRequest("RULE_QL"), 99L)).getMessage());

        when(typeMapper.selectBatchIds(anyCollection())).thenReturn(List.of(
                qualificationType(1L, "SUPPLIER", "INACTIVE", 30, "WARNING_ONLY")));
        assertThrows(ServiceException.class, () -> service.create(validRequest("RULE_QL"), 99L));

        when(typeMapper.selectBatchIds(anyCollection())).thenReturn(List.of(
                qualificationType(1L, "SUPPLIER", "ACTIVE", 30, "WARNING_ONLY")));
        assertEquals("分类维度不能为空", assertThrows(ServiceException.class,
                () -> service.create(validRequestWithScopes(List.of(scope(null, 11L, null, null, null,
                        1L, "SUPPLIER", 1, 30, "WARNING_ONLY", 0))), 99L)).getMessage());
        assertEquals("分类ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(validRequestWithScopes(List.of(scope("SUBJECT_NATURE", null, null,
                        null, null, 1L, "SUPPLIER", 1, 30, "WARNING_ONLY", 0))), 99L)).getMessage());
        assertThrows(ServiceException.class, () -> service.create(validRequestWithScopes(List.of(
                scope("SUBJECT_NATURE", 12L, null, null, null, 1L, "SUPPLIER", 1, 30,
                        "WARNING_ONLY", 0))), 99L));
        assertThrows(ServiceException.class, () -> service.create(validRequestWithScopes(List.of(
                scope("SUBJECT_NATURE", 999L, null, null, null, 1L, "SUPPLIER", 1, 30,
                        "WARNING_ONLY", 0))), 99L));
        assertThrows(ServiceException.class, () -> service.create(validRequestWithScopes(List.of(
                scope("SUBJECT_NATURE", 11L, null, null, "BAD", 1L, "SUPPLIER", 1, 30,
                        "WARNING_ONLY", 0))), 99L));
        assertThrows(ServiceException.class, () -> service.create(validRequestWithScopes(List.of(
                scope("SUBJECT_NATURE", 11L, null, null, null, 1L, "SUPPLIER", 1, -1,
                        "WARNING_ONLY", 0))), 99L));
        assertThrows(ServiceException.class, () -> service.create(validRequestWithScopes(List.of(
                scope("SUBJECT_NATURE", 11L, null, null, null, 1L, "SUPPLIER", 1, 30,
                        "BAD_ACTION", 0))), 99L));
        assertThrows(ServiceException.class, () -> service.create(validRequestWithScopes(List.of(
                scope("SUBJECT_NATURE", 11L, null, null, null, 1L, "SUPPLIER", 1, 30,
                        "WARNING_ONLY", 2))), 99L));
        verify(ruleMapper, never()).insert(any(ScmSupplierQualificationRule.class));
    }

    @Test
    void createRejectsDuplicateScopesAndDuplicateKeyRace()
    {
        RuleScopeInput duplicate = scope("SUBJECT_NATURE", 11L, null, null, null,
                1L, "SUPPLIER", 1, 30, "WARNING_ONLY", 0);
        assertEquals("资质规则适用范围不能重复", assertThrows(ServiceException.class,
                () -> service.create(validRequestWithScopes(List.of(duplicate, duplicate)), 99L)).getMessage());

        when(ruleMapper.insert(any(ScmSupplierQualificationRule.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(validRequest("RULE_QL"), 99L));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
    }

    @Test
    void updateOnlyDraftReplacesScopesAndRejectsIdentityChange()
    {
        ScmSupplierQualificationRule existing = rule(500L, "RULE_QL", "DRAFT");
        when(ruleMapper.selectByIdForUpdate(500L)).thenReturn(existing);
        when(ruleMapper.updateById(existing)).thenReturn(1);
        when(scopeMapper.insert(any(ScmSupplierQualificationRuleScope.class))).thenReturn(1);

        RuleDetailVO detail = service.update(500L, new RuleSaveRequest(" rule_ql ", " 新规则 ",
                now.plusHours(1), now.plusDays(20), 50, "新说明",
                List.of(scope("SUBJECT_NATURE", 11L, null, null, null, 1L, "SUPPLIER",
                        1, 30, "WARNING_ONLY", 0))), 99L);

        assertEquals(500L, existing.getId());
        assertEquals("RULE_QL", existing.getRuleCode());
        assertEquals("新规则", existing.getRuleName());
        assertEquals(50, existing.getPriority());
        assertEquals("新说明", existing.getDescription());
        verify(scopeMapper).delete(any());
        verify(scopeMapper).insert(any(ScmSupplierQualificationRuleScope.class));
        assertEquals("新规则", detail.rule().ruleName());
        assertEquals(1, detail.scopes().size());

        assertEquals("规则编码不允许修改", assertThrows(ServiceException.class,
                () -> service.update(500L, new RuleSaveRequest("RULE_OTHER", "新规则",
                        now, null, 10, null, validRequest("RULE_QL").scopes()), 99L)).getMessage());
        existing.setRuleStatus("ACTIVE");
        assertEquals("仅草稿状态的资质规则允许修改", assertThrows(ServiceException.class,
                () -> service.update(500L, validRequest("RULE_QL"), 99L)).getMessage());

        ServiceException notFound = assertThrows(ServiceException.class,
                () -> service.update(999L, validRequest("RULE_QL"), 99L));
        assertEquals(HttpStatus.NOT_FOUND, notFound.getCode());
    }

    @Test
    void updateRejectsDuplicateKeyRace()
    {
        ScmSupplierQualificationRule existing = rule(500L, "RULE_QL", "DRAFT");
        when(ruleMapper.selectByIdForUpdate(500L)).thenReturn(existing);
        when(ruleMapper.updateById(existing)).thenThrow(new DuplicateKeyException("dup"));
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(500L, validRequest("RULE_QL"), 99L));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
    }

    @Test
    void activateValidatesReadyStateDeactivatesSiblingsAndActivates()
    {
        ScmSupplierQualificationRule draft = rule(500L, "RULE_QL", "DRAFT");
        draft.setExpireAt(now.plusDays(10));
        when(ruleMapper.selectByIdForUpdate(500L)).thenReturn(draft);
        ScmSupplierQualificationRuleScope stored = storedScope(500L, 1L);
        when(scopeMapper.selectByRuleId(500L)).thenReturn(List.of(stored));
        when(ruleMapper.deactivateOtherActive("RULE_QL", 500L)).thenReturn(1);
        when(ruleMapper.updateById(draft)).thenReturn(1);

        RuleDetailVO detail = service.activate(500L);

        assertEquals("ACTIVE", draft.getRuleStatus());
        verify(ruleMapper).deactivateOtherActive("RULE_QL", 500L);
        assertEquals("ACTIVE", detail.rule().ruleStatus());
    }

    @Test
    void activateRejectsExpiredEmptyInactiveTypeAndWrongStatus()
    {
        ServiceException notFound = assertThrows(ServiceException.class, () -> service.activate(999L));
        assertEquals(HttpStatus.NOT_FOUND, notFound.getCode());

        ScmSupplierQualificationRule draft = rule(500L, "RULE_QL", "DRAFT");
        draft.setExpireAt(now.minusMinutes(1));
        when(ruleMapper.selectByIdForUpdate(500L)).thenReturn(draft);
        assertEquals("资质规则已过期，不能启用", assertThrows(ServiceException.class,
                () -> service.activate(500L)).getMessage());

        draft.setExpireAt(null);
        when(scopeMapper.selectByRuleId(500L)).thenReturn(List.of());
        assertEquals("资质规则适用范围不能为空", assertThrows(ServiceException.class,
                () -> service.activate(500L)).getMessage());

        when(scopeMapper.selectByRuleId(500L)).thenReturn(List.of(storedScope(500L, 1L)));
        when(typeMapper.selectBatchIds(anyCollection())).thenReturn(List.of(
                qualificationType(1L, "SUPPLIER", "INACTIVE", 30, "WARNING_ONLY")));
        assertThrows(ServiceException.class, () -> service.activate(500L));

        when(typeMapper.selectBatchIds(anyCollection())).thenReturn(List.of(
                qualificationType(1L, "SUPPLIER", "ACTIVE", 30, "WARNING_ONLY")));
        draft.setRuleStatus("ACTIVE");
        assertEquals("仅草稿状态的资质规则允许启用", assertThrows(ServiceException.class,
                () -> service.activate(500L)).getMessage());
        verify(ruleMapper, never()).deactivateOtherActive(any(), any());
    }

    @Test
    void deactivateRequiresActiveRule()
    {
        ScmSupplierQualificationRule active = rule(500L, "RULE_QL", "ACTIVE");
        when(ruleMapper.selectByIdForUpdate(500L)).thenReturn(active);
        when(scopeMapper.selectByRuleId(500L)).thenReturn(List.of());
        RuleDetailVO detail = service.deactivate(500L);
        assertEquals("INACTIVE", detail.rule().ruleStatus());
        verify(ruleMapper).updateById(active);
        assertEquals("仅启用中的资质规则允许停用", assertThrows(ServiceException.class,
                () -> service.deactivate(500L)).getMessage());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ServiceException.class, () -> service.deactivate(999L)).getCode());
    }

    @Test
    void detailAndPageWork()
    {
        when(ruleMapper.selectById(500L)).thenReturn(rule(500L, "RULE_QL", "ACTIVE"));
        when(scopeMapper.selectByRuleId(500L)).thenReturn(List.of(storedScope(500L, 1L)));
        RuleDetailVO detail = service.detail(500L);
        assertEquals("RULE_QL", detail.rule().ruleCode());
        assertEquals(1, detail.scopes().size());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ServiceException.class, () -> service.detail(999L)).getCode());

        IPage<ScmSupplierQualificationRule> result = new Page<>(1, 10, 1);
        result.setRecords(List.of(rule(500L, "RULE_QL", "ACTIVE")));
        when(ruleMapper.selectPage(any(), any())).thenReturn(result);
        RuleQuery query = new RuleQuery();
        query.setKeyword("资质");
        query.setRuleCode("rule_ql");
        query.setRuleStatus("active");
        IPage<?> page = service.page(new Page<>(1, 10), query);
        assertEquals(1, page.getTotal());
        query.setRuleStatus("BAD");
        assertThrows(ServiceException.class, () -> service.page(new Page<>(1, 10), query));
    }

    private RuleSaveRequest validRequest(String ruleCode)
    {
        return new RuleSaveRequest(ruleCode, "资质规则", now.minusHours(1), now.plusDays(30), 100,
                null, List.of(scope("SUBJECT_NATURE", 11L, null, null, null, 1L, "SUPPLIER",
                        1, 30, "WARNING_ONLY", 0)));
    }

    private RuleSaveRequest validRequestWithScopes(List<RuleScopeInput> scopes)
    {
        return new RuleSaveRequest("RULE_QL", "资质规则", now.minusHours(1), now.plusDays(30), 100,
                null, scopes);
    }

    private RuleScopeInput scope(String categoryDimension, Long categoryId, String businessScopeCode,
            Long materialCategoryId, String riskLevel, Long qualificationTypeId, String ownerType,
            Integer requiredFlag, Integer warningDays, String expiryAction, Integer isExclude)
    {
        return new RuleScopeInput(categoryDimension, categoryId, businessScopeCode, materialCategoryId,
                riskLevel, qualificationTypeId, ownerType, requiredFlag, warningDays, expiryAction,
                isExclude);
    }

    private ScmSupplierCategory category(Long id, String dimension, String status)
    {
        ScmSupplierCategory category = new ScmSupplierCategory();
        category.setId(id);
        category.setCategoryDimension(dimension);
        category.setStatus(status);
        return category;
    }

    private ScmSupplierQualificationType qualificationType(Long id, String ownerType, String status,
            int warningDays, String expiryAction)
    {
        ScmSupplierQualificationType type = new ScmSupplierQualificationType();
        type.setId(id);
        type.setQualificationTypeCode("QL_BIZ");
        type.setQualificationTypeName("营业执照");
        type.setQualificationCategory("BUSINESS_LICENSE");
        type.setOwnerType(ownerType);
        type.setRequiredReview(1);
        type.setExpiryRequired(0);
        type.setDefaultWarningDays(warningDays);
        type.setDefaultExpiryAction(expiryAction);
        type.setStatus(status);
        type.setSortOrder(0);
        return type;
    }

    private ScmSupplierQualificationRule rule(Long id, String code, String status)
    {
        ScmSupplierQualificationRule rule = new ScmSupplierQualificationRule();
        rule.setId(id);
        rule.setRuleCode(code);
        rule.setRuleName("资质规则");
        rule.setVersionNo(1);
        rule.setRuleStatus(status);
        rule.setEffectiveAt(now.minusHours(1));
        rule.setPriority(100);
        rule.setCreatedBy(99L);
        rule.setCreatedAt(now);
        return rule;
    }

    private ScmSupplierQualificationRuleScope storedScope(Long ruleId, Long typeId)
    {
        ScmSupplierQualificationRuleScope scope = new ScmSupplierQualificationRuleScope();
        scope.setId(1L);
        scope.setRuleId(ruleId);
        scope.setQualificationTypeId(typeId);
        scope.setOwnerType("SUPPLIER");
        scope.setRequiredFlag(1);
        scope.setWarningDays(30);
        scope.setExpiryAction("WARNING_ONLY");
        scope.setIsExclude(0);
        scope.setCreatedAt(now);
        return scope;
    }
}
