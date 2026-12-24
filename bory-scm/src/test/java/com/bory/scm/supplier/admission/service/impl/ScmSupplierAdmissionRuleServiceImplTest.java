package com.bory.scm.supplier.admission.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRule;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRuleScope;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRuleStep;
import com.bory.scm.supplier.admission.dto.ScmSupplierAdmissionDtos.RuleSaveRequest;
import com.bory.scm.supplier.admission.dto.ScmSupplierAdmissionDtos.RuleStepInput;
import com.bory.scm.supplier.admission.dto.ScmSupplierAdmissionDtos.RuleScopeInput;
import com.bory.scm.supplier.admission.mapper.ScmSupplierAdmissionRuleMapper;
import com.bory.scm.supplier.admission.mapper.ScmSupplierAdmissionRuleScopeMapper;
import com.bory.scm.supplier.admission.mapper.ScmSupplierAdmissionRuleStepMapper;
import com.bory.scm.supplier.admission.vo.ScmSupplierAdmissionVOs.RuleDetailVO;
import com.bory.scm.supplier.master.domain.ScmSupplierCategory;
import com.bory.scm.supplier.master.mapper.ScmSupplierCategoryMapper;

class ScmSupplierAdmissionRuleServiceImplTest
{
    private ScmSupplierAdmissionRuleMapper ruleMapper;
    private ScmSupplierAdmissionRuleScopeMapper scopeMapper;
    private ScmSupplierAdmissionRuleStepMapper stepMapper;
    private ScmSupplierCategoryMapper categoryMapper;
    private ScmSupplierAdmissionRuleServiceImpl service;
    private LocalDateTime now;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ScmSupplierAdmissionRule.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierAdmissionRuleScope.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierAdmissionRuleStep.class);
        ruleMapper = mock(ScmSupplierAdmissionRuleMapper.class);
        scopeMapper = mock(ScmSupplierAdmissionRuleScopeMapper.class);
        stepMapper = mock(ScmSupplierAdmissionRuleStepMapper.class);
        categoryMapper = mock(ScmSupplierCategoryMapper.class);
        now = LocalDateTime.now();
        when(categoryMapper.selectBatchIds(anyCollection())).thenReturn(List.of(
                category(11L, "主体性质", "SUBJECT_NATURE", "ACTIVE"),
                category(12L, "经营品类", "BUSINESS_SCOPE", "ACTIVE")));
        service = new ScmSupplierAdmissionRuleServiceImpl(ruleMapper, scopeMapper, stepMapper, categoryMapper);
    }

    @Test
    void createRuleGeneratesVersionAndPersistsScopesAndSteps()
    {
        when(ruleMapper.insert(any(ScmSupplierAdmissionRule.class))).thenReturn(1);
        when(scopeMapper.insert(any(ScmSupplierAdmissionRuleScope.class))).thenReturn(1);
        when(stepMapper.insert(any(ScmSupplierAdmissionRuleStep.class))).thenReturn(1);

        RuleDetailVO detail = service.create(request(" adm_std ", " 标准准入规则 ", 2,
                now.minusHours(1), now.plusDays(30),
                List.of(scope("subject_nature", 11L, null, null, null),
                        scope("business_scope", 12L, "wholesale", 77L, 0)),
                List.of(step(1, 201L, " supplier:admission:review ", null),
                        step(2, 202L, "supplier:admission:approve", 1))), null);

        ArgumentCaptor<ScmSupplierAdmissionRule> ruleCaptor = ArgumentCaptor.forClass(ScmSupplierAdmissionRule.class);
        verify(ruleMapper).insert(ruleCaptor.capture());
        ScmSupplierAdmissionRule saved = ruleCaptor.getValue();
        assertNotNull(saved.getId());
        assertEquals("ADM_STD", saved.getRuleCode());
        assertEquals("标准准入规则", saved.getRuleName());
        assertEquals(1, saved.getVersionNo());
        assertEquals("DRAFT", saved.getRuleStatus());
        assertEquals(2, saved.getMaxReviewLevel());
        assertEquals(now.minusHours(1), saved.getEffectiveAt());
        assertEquals(now.plusDays(30), saved.getExpireAt());
        assertNotNull(saved.getCreatedAt());
        verify(ruleMapper).selectMaxVersionNoByRuleCode("ADM_STD");

        ArgumentCaptor<ScmSupplierAdmissionRuleScope> scopeCaptor =
                ArgumentCaptor.forClass(ScmSupplierAdmissionRuleScope.class);
        verify(scopeMapper, org.mockito.Mockito.times(2)).insert(scopeCaptor.capture());
        List<ScmSupplierAdmissionRuleScope> scopes = scopeCaptor.getAllValues();
        assertEquals(saved.getId(), scopes.get(0).getRuleId());
        assertEquals("SUBJECT_NATURE", scopes.get(0).getCategoryDimension());
        assertEquals(11L, scopes.get(0).getCategoryId());
        assertEquals(0, scopes.get(0).getIsExclude());
        assertEquals("WHOLESALE", scopes.get(1).getBusinessScopeCode());
        assertEquals(77L, scopes.get(1).getMaterialCategoryId());
        assertEquals(0, scopes.get(1).getIsExclude());
        assertNotNull(scopes.get(0).getId());
        assertNotNull(scopes.get(0).getCreatedAt());

        ArgumentCaptor<ScmSupplierAdmissionRuleStep> stepCaptor =
                ArgumentCaptor.forClass(ScmSupplierAdmissionRuleStep.class);
        verify(stepMapper, org.mockito.Mockito.times(2)).insert(stepCaptor.capture());
        List<ScmSupplierAdmissionRuleStep> steps = stepCaptor.getAllValues();
        assertEquals(saved.getId(), steps.get(0).getRuleId());
        assertEquals(1, steps.get(0).getStepNo());
        assertEquals(201L, steps.get(0).getDepartmentId());
        assertEquals("supplier:admission:review", steps.get(0).getPermissionCode());
        assertEquals(1, steps.get(0).getRequiredFlag());
        assertEquals(2, steps.get(1).getStepNo());
        assertEquals(1, steps.get(1).getRequiredFlag());
        assertNotNull(steps.get(0).getId());
        assertNotNull(steps.get(0).getCreatedAt());

        assertEquals("DRAFT", detail.rule().ruleStatus());
        assertEquals(1, detail.rule().versionNo());
        assertEquals(2, detail.scopes().size());
        assertEquals(2, detail.steps().size());
    }

    @Test
    void createNewVersionIncrementsVersionNoByRuleCode()
    {
        when(ruleMapper.selectMaxVersionNoByRuleCode("ADM_STD")).thenReturn(2);
        when(ruleMapper.insert(any(ScmSupplierAdmissionRule.class))).thenReturn(1);

        RuleDetailVO detail = service.create(validRequest("ADM_STD"), null);

        assertEquals(3, detail.rule().versionNo());
        verify(ruleMapper).selectMaxVersionNoByRuleCode("ADM_STD");
    }

    @Test
    void createRejectsInvalidRuleFields()
    {
        assertEquals("规则编码不能为空",
                assertThrows(ServiceException.class, () -> service.create(request(" ", "规则", 1,
                        now, null, List.of(scope("SUBJECT_NATURE", 11L, null, null, 0)),
                        List.of(step(1, null, "P", 1))), null)).getMessage());
        assertEquals("规则名称不能为空",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", " ", 1,
                        now, null, List.of(scope("SUBJECT_NATURE", 11L, null, null, 0)),
                        List.of(step(1, null, "P", 1))), null)).getMessage());
        assertEquals("生效时间不能为空",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", 1,
                        null, null, List.of(scope("SUBJECT_NATURE", 11L, null, null, 0)),
                        List.of(step(1, null, "P", 1))), null)).getMessage());
        assertEquals("失效时间必须晚于生效时间",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", 1,
                        now, now, List.of(scope("SUBJECT_NATURE", 11L, null, null, 0)),
                        List.of(step(1, null, "P", 1))), null)).getMessage());
        assertEquals("最大审核层级只能是1或2",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", 3,
                        now, null, List.of(scope("SUBJECT_NATURE", 11L, null, null, 0)),
                        List.of(step(1, null, "P", 1))), null)).getMessage());
        assertEquals("最大审核层级只能是1或2",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", null,
                        now, null, List.of(scope("SUBJECT_NATURE", 11L, null, null, 0)),
                        List.of(step(1, null, "P", 1))), null)).getMessage());
    }

    @Test
    void createRejectsEmptyOrInvalidScopes()
    {
        assertEquals("准入规则适用范围不能为空",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", 1,
                        now, null, List.of(), List.of(step(1, null, "P", 1))), null)).getMessage());
        assertEquals("分类维度取值不合法：BAD",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", 1,
                        now, null, List.of(scope("BAD", 11L, null, null, 0)),
                        List.of(step(1, null, "P", 1))), null)).getMessage());
        assertEquals("分类ID不能为空",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", 1,
                        now, null, List.of(scope("SUBJECT_NATURE", null, null, null, 0)),
                        List.of(step(1, null, "P", 1))), null)).getMessage());
        assertEquals("供应商分类不存在：999",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", 1,
                        now, null, List.of(scope("SUBJECT_NATURE", 999L, null, null, 0)),
                        List.of(step(1, null, "P", 1))), null)).getMessage());
        assertEquals("分类维度与供应商分类不一致：11",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", 1,
                        now, null, List.of(scope("BUSINESS_SCOPE", 11L, null, null, 0)),
                        List.of(step(1, null, "P", 1))), null)).getMessage());
        assertEquals("准入规则适用范围不能重复",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", 1,
                        now, null, List.of(scope("SUBJECT_NATURE", 11L, null, null, 0),
                                scope("SUBJECT_NATURE", 11L, null, null, 0)),
                        List.of(step(1, null, "P", 1))), null)).getMessage());
        assertEquals("是否排除只能是0或1",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", 1,
                        now, null, List.of(scope("SUBJECT_NATURE", 11L, null, null, 2)),
                        List.of(step(1, null, "P", 1))), null)).getMessage());
    }

    @Test
    void createRejectsInactiveCategory()
    {
        when(categoryMapper.selectBatchIds(anyCollection())).thenReturn(List.of(
                category(11L, "停用分类", "SUBJECT_NATURE", "INACTIVE")));

        ServiceException e = assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", 1,
                now, null, List.of(scope("SUBJECT_NATURE", 11L, null, null, 0)),
                List.of(step(1, null, "P", 1))), null));
        assertEquals("供应商分类已停用：停用分类", e.getMessage());
    }

    @Test
    void createRejectsInvalidSteps()
    {
        assertEquals("准入审核环节不能为空",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", 1,
                        now, null, List.of(scope("SUBJECT_NATURE", 11L, null, null, 0)),
                        List.of()), null)).getMessage());
        assertEquals("审核环节数量不能超过最大审核层级",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", 1,
                        now, null, List.of(scope("SUBJECT_NATURE", 11L, null, null, 0)),
                        List.of(step(1, null, "P1", 1), step(2, null, "P2", 1))), null)).getMessage());
        assertEquals("审核层级必须从1开始且连续",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", 2,
                        now, null, List.of(scope("SUBJECT_NATURE", 11L, null, null, 0)),
                        List.of(step(2, null, "P1", 1))), null)).getMessage());
        assertEquals("审核层级不能重复",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", 2,
                        now, null, List.of(scope("SUBJECT_NATURE", 11L, null, null, 0)),
                        List.of(step(1, null, "P1", 1), step(1, null, "P2", 1))), null)).getMessage());
        assertEquals("审核权限编码不能为空",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", 1,
                        now, null, List.of(scope("SUBJECT_NATURE", 11L, null, null, 0)),
                        List.of(step(1, null, " ", 1))), null)).getMessage());
        assertEquals("是否必审只能是0或1",
                assertThrows(ServiceException.class, () -> service.create(request("ADM", "规则", 1,
                        now, null, List.of(scope("SUBJECT_NATURE", 11L, null, null, 0)),
                        List.of(step(1, null, "P1", 3))), null)).getMessage());
    }

    @Test
    void updateDraftRuleReplacesScopesAndSteps()
    {
        ScmSupplierAdmissionRule existing = rule(500L, "ADM", 1, "DRAFT", now.minusDays(1), null, 1);
        when(ruleMapper.selectByIdForUpdate(500L)).thenReturn(existing);
        when(ruleMapper.updateById(any(ScmSupplierAdmissionRule.class))).thenReturn(1);
        when(scopeMapper.delete(any())).thenReturn(1);
        when(stepMapper.delete(any())).thenReturn(1);

        RuleDetailVO detail = service.update(500L, request("ADM", "新名称", 2, now, now.plusDays(10),
                List.of(scope("SUBJECT_NATURE", 11L, null, null, 0)),
                List.of(step(1, null, "supplier:admission:review", 1))), null);

        ArgumentCaptor<ScmSupplierAdmissionRule> ruleCaptor = ArgumentCaptor.forClass(ScmSupplierAdmissionRule.class);
        verify(ruleMapper).updateById(ruleCaptor.capture());
        ScmSupplierAdmissionRule updated = ruleCaptor.getValue();
        assertEquals(500L, updated.getId());
        assertEquals("ADM", updated.getRuleCode());
        assertEquals(1, updated.getVersionNo());
        assertEquals("新名称", updated.getRuleName());
        assertEquals(2, updated.getMaxReviewLevel());
        assertEquals("DRAFT", updated.getRuleStatus());
        verify(scopeMapper).delete(any());
        verify(stepMapper).delete(any());
        verify(scopeMapper).insert(any(ScmSupplierAdmissionRuleScope.class));
        verify(stepMapper).insert(any(ScmSupplierAdmissionRuleStep.class));
        assertEquals("新名称", detail.rule().ruleName());
    }

    @Test
    void updateRejectsPublishedRule()
    {
        when(ruleMapper.selectByIdForUpdate(500L)).thenReturn(rule(500L, "ADM", 1, "ACTIVE", now.minusDays(1), null, 1));

        ServiceException e = assertThrows(ServiceException.class, () -> service.update(500L, validRequest("ADM"), null));
        assertEquals("仅草稿状态的准入规则允许修改", e.getMessage());
        verify(ruleMapper, never()).updateById(any(ScmSupplierAdmissionRule.class));
        verify(scopeMapper, never()).delete(any());
    }

    @Test
    void activateDraftRuleRetiresOlderSameCodeActiveVersion()
    {
        ScmSupplierAdmissionRule draft = rule(500L, "ADM_STD", 2, "DRAFT", now.minusHours(1), now.plusDays(30), 2);
        ScmSupplierAdmissionRule oldActive = rule(400L, "ADM_STD", 1, "ACTIVE", now.minusDays(10), null, 2);
        when(ruleMapper.selectByIdForUpdate(500L)).thenReturn(draft);
        when(scopeMapper.selectByRuleId(500L)).thenReturn(List.of(
                scopeEntity(1L, 500L, "SUBJECT_NATURE", 11L, null, null, 0),
                scopeEntity(2L, 500L, "BUSINESS_SCOPE", 12L, "WHOLESALE", null, 0)));
        when(stepMapper.selectByRuleId(500L)).thenReturn(List.of(
                stepEntity(10L, 500L, 1, 201L, "supplier:admission:review", 1),
                stepEntity(11L, 500L, 2, 202L, "supplier:admission:approve", 1)));
        when(ruleMapper.selectActiveRules()).thenReturn(List.of(oldActive));
        when(ruleMapper.updateById(any(ScmSupplierAdmissionRule.class))).thenReturn(1);

        RuleDetailVO detail = service.activate(500L);

        ArgumentCaptor<ScmSupplierAdmissionRule> captor = ArgumentCaptor.forClass(ScmSupplierAdmissionRule.class);
        verify(ruleMapper).updateById(captor.capture());
        assertEquals("ACTIVE", captor.getValue().getRuleStatus());
        verify(ruleMapper).deactivateOtherActive("ADM_STD", 500L);
        assertEquals("ACTIVE", detail.rule().ruleStatus());
    }

    @Test
    void activateRejectsOverlapWithOtherActiveRule()
    {
        ScmSupplierAdmissionRule draft = rule(500L, "ADM_NEW", 1, "DRAFT", now.minusHours(1), now.plusDays(30), 1);
        ScmSupplierAdmissionRule other = rule(600L, "ADM_OLD", 1, "ACTIVE", now.minusDays(1), null, 1);
        when(ruleMapper.selectByIdForUpdate(500L)).thenReturn(draft);
        when(scopeMapper.selectByRuleId(500L)).thenReturn(List.of(
                scopeEntity(1L, 500L, "SUBJECT_NATURE", 11L, null, null, 0)));
        when(stepMapper.selectByRuleId(500L)).thenReturn(List.of(
                stepEntity(10L, 500L, 1, null, "supplier:admission:review", 1)));
        when(ruleMapper.selectActiveRules()).thenReturn(List.of(other));
        when(scopeMapper.selectByRuleId(600L)).thenReturn(List.of(
                scopeEntity(2L, 600L, "SUBJECT_NATURE", 11L, null, null, 0)));

        ServiceException e = assertThrows(ServiceException.class, () -> service.activate(500L));
        assertEquals("准入规则范围与其他启用中的规则冲突：ADM_OLD", e.getMessage());
        assertEquals(HttpStatus.CONFLICT, e.getCode());
        verify(ruleMapper, never()).updateById(any(ScmSupplierAdmissionRule.class));
        verify(ruleMapper, never()).deactivateOtherActive(any(), any());
    }

    @Test
    void activateRejectsNonDraftOrExpiredRule()
    {
        when(ruleMapper.selectByIdForUpdate(500L)).thenReturn(rule(500L, "ADM", 1, "ACTIVE", now.minusDays(1), null, 1));
        assertEquals("仅草稿状态的准入规则允许启用",
                assertThrows(ServiceException.class, () -> service.activate(500L)).getMessage());

        when(ruleMapper.selectByIdForUpdate(501L)).thenReturn(
                rule(501L, "ADM2", 1, "DRAFT", now.minusDays(2), now.minusMinutes(1), 1));
        assertEquals("准入规则已过期，不能启用",
                assertThrows(ServiceException.class, () -> service.activate(501L)).getMessage());
    }

    @Test
    void deactivateActiveRuleAndRejectDraft()
    {
        when(ruleMapper.selectByIdForUpdate(500L)).thenReturn(rule(500L, "ADM", 1, "ACTIVE", now.minusDays(1), null, 1));
        when(ruleMapper.updateById(any(ScmSupplierAdmissionRule.class))).thenReturn(1);
        when(scopeMapper.selectByRuleId(500L)).thenReturn(List.of());
        when(stepMapper.selectByRuleId(500L)).thenReturn(List.of());

        RuleDetailVO detail = service.deactivate(500L);
        assertEquals("INACTIVE", detail.rule().ruleStatus());

        when(ruleMapper.selectByIdForUpdate(501L)).thenReturn(rule(501L, "ADM2", 1, "DRAFT", now.minusDays(1), null, 1));
        assertEquals("仅启用中的准入规则允许停用",
                assertThrows(ServiceException.class, () -> service.deactivate(501L)).getMessage());
    }

    @Test
    void detailReturnsScopesAndStepsAndRejectsMissingRule()
    {
        when(ruleMapper.selectById(500L)).thenReturn(rule(500L, "ADM", 1, "ACTIVE", now.minusDays(1), null, 2));
        when(scopeMapper.selectByRuleId(500L)).thenReturn(List.of(
                scopeEntity(1L, 500L, "SUBJECT_NATURE", 11L, null, null, 0)));
        when(stepMapper.selectByRuleId(500L)).thenReturn(List.of(
                stepEntity(10L, 500L, 1, null, "supplier:admission:review", 1),
                stepEntity(11L, 500L, 2, null, "supplier:admission:approve", 1)));

        RuleDetailVO detail = service.detail(500L);
        assertEquals("ADM", detail.rule().ruleCode());
        assertEquals(1, detail.scopes().size());
        assertEquals(2, detail.steps().size());

        when(ruleMapper.selectById(999L)).thenReturn(null);
        ServiceException e = assertThrows(ServiceException.class, () -> service.detail(999L));
        assertEquals(HttpStatus.NOT_FOUND, e.getCode());
    }

    private RuleSaveRequest validRequest(String code)
    {
        return request(code, "规则", 1, now.minusHours(1), now.plusDays(30),
                List.of(scope("SUBJECT_NATURE", 11L, null, null, 0)),
                List.of(step(1, null, "supplier:admission:review", 1)));
    }

    private RuleSaveRequest request(String code, String name, Integer maxReviewLevel, LocalDateTime effectiveAt,
            LocalDateTime expireAt, List<RuleScopeInput> scopes, List<RuleStepInput> steps)
    {
        return new RuleSaveRequest(code, name, effectiveAt, expireAt, maxReviewLevel, scopes, steps);
    }

    private RuleScopeInput scope(String dimension, Long categoryId, String businessScopeCode,
            Long materialCategoryId, Integer isExclude)
    {
        return new RuleScopeInput(dimension, categoryId, businessScopeCode, materialCategoryId, isExclude);
    }

    private RuleStepInput step(Integer stepNo, Long departmentId, String permissionCode, Integer requiredFlag)
    {
        return new RuleStepInput(stepNo, departmentId, permissionCode, requiredFlag);
    }

    private ScmSupplierAdmissionRule rule(Long id, String code, int versionNo, String status,
            LocalDateTime effectiveAt, LocalDateTime expireAt, int maxReviewLevel)
    {
        ScmSupplierAdmissionRule rule = new ScmSupplierAdmissionRule();
        rule.setId(id);
        rule.setRuleCode(code);
        rule.setRuleName("规则" + id);
        rule.setVersionNo(versionNo);
        rule.setRuleStatus(status);
        rule.setEffectiveAt(effectiveAt);
        rule.setExpireAt(expireAt);
        rule.setMaxReviewLevel(maxReviewLevel);
        rule.setCreatedAt(now.minusDays(1));
        return rule;
    }

    private ScmSupplierAdmissionRuleScope scopeEntity(Long id, Long ruleId, String dimension, Long categoryId,
            String businessScopeCode, Long materialCategoryId, int isExclude)
    {
        ScmSupplierAdmissionRuleScope scope = new ScmSupplierAdmissionRuleScope();
        scope.setId(id);
        scope.setRuleId(ruleId);
        scope.setCategoryDimension(dimension);
        scope.setCategoryId(categoryId);
        scope.setBusinessScopeCode(businessScopeCode);
        scope.setMaterialCategoryId(materialCategoryId);
        scope.setIsExclude(isExclude);
        scope.setCreatedAt(now);
        return scope;
    }

    private ScmSupplierAdmissionRuleStep stepEntity(Long id, Long ruleId, int stepNo, Long departmentId,
            String permissionCode, int requiredFlag)
    {
        ScmSupplierAdmissionRuleStep step = new ScmSupplierAdmissionRuleStep();
        step.setId(id);
        step.setRuleId(ruleId);
        step.setStepNo(stepNo);
        step.setDepartmentId(departmentId);
        step.setPermissionCode(permissionCode);
        step.setRequiredFlag(requiredFlag);
        step.setCreatedAt(now);
        return step;
    }

    private ScmSupplierCategory category(Long id, String name, String dimension, String status)
    {
        ScmSupplierCategory category = new ScmSupplierCategory();
        category.setId(id);
        category.setCategoryCode("C" + id);
        category.setCategoryName(name);
        category.setCategoryDimension(dimension);
        category.setStatus(status);
        return category;
    }
}
