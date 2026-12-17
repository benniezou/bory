package com.bory.gad.resource.category;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.category.constants.ResourceAttributeConstants;
import com.bory.gad.resource.category.constants.ResourceRuleConstants;
import com.bory.gad.resource.category.domain.ResourceAttributeField;
import com.bory.gad.resource.category.domain.ResourceAttributeTemplate;
import com.bory.gad.resource.category.domain.ResourceCategoryAttribute;
import com.bory.gad.resource.category.domain.ResourceCategoryRule;
import com.bory.gad.resource.category.domain.ResourceCategoryRuleHistory;
import com.bory.gad.resource.category.domain.ResourceCategoryTemplate;
import com.bory.gad.resource.category.mapper.ResourceAttributeFieldMapper;
import com.bory.gad.resource.category.mapper.ResourceAttributeTemplateMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryAttributeMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryRuleHistoryMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryRuleMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryTemplateMapper;
import com.bory.gad.resource.category.service.impl.ResourceAttributeFieldTxService;
import com.bory.gad.resource.category.service.impl.ResourceAttributeTemplateTxService;
import com.bory.gad.resource.category.service.impl.ResourceCategoryAttributeTxService;
import com.bory.gad.resource.category.service.impl.ResourceCategoryRuleTxService;
import com.bory.gad.resource.category.service.impl.ResourceCategoryTemplateTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 模板/字段/绑定/专属属性/规则写事务守卫：唯一键冲突翻译、CAS 拦截、审计仅在给定公司时落笔、
 * 幂等记录与历史审核字段填充。
 */
class ResourceConfigTxGuardTest extends ResourceCategoryGuardTestBase {

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private ResourceCategoryRuleMapper ruleMapper;

    private ResourceCategoryRuleHistoryMapper historyMapper;

    private ResourceCategoryRuleTxService ruleTxService;

    private ResourceAttributeTemplateMapper templateMapper;

    private ResourceAttributeTemplateTxService templateTxService;

    private ResourceAttributeFieldMapper fieldMapper;

    private ResourceAttributeFieldTxService fieldTxService;

    private ResourceCategoryTemplateMapper bindingMapper;

    private ResourceCategoryTemplateTxService bindingTxService;

    private ResourceCategoryAttributeMapper attributeMapper;

    private ResourceCategoryAttributeTxService attributeTxService;

    @BeforeEach
    void setUp() {
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        ruleMapper = mock(ResourceCategoryRuleMapper.class);
        historyMapper = mock(ResourceCategoryRuleHistoryMapper.class);
        ruleTxService = new ResourceCategoryRuleTxService(ruleMapper, historyMapper, auditTrail, idempotencyGuard);
        templateMapper = mock(ResourceAttributeTemplateMapper.class);
        templateTxService = new ResourceAttributeTemplateTxService(templateMapper, auditTrail, idempotencyGuard);
        fieldMapper = mock(ResourceAttributeFieldMapper.class);
        fieldTxService = new ResourceAttributeFieldTxService(fieldMapper, auditTrail, idempotencyGuard);
        bindingMapper = mock(ResourceCategoryTemplateMapper.class);
        bindingTxService = new ResourceCategoryTemplateTxService(bindingMapper, auditTrail, idempotencyGuard);
        attributeMapper = mock(ResourceCategoryAttributeMapper.class);
        attributeTxService = new ResourceCategoryAttributeTxService(attributeMapper, auditTrail, idempotencyGuard);
    }

    // ------------------------------------------------------------ 规则写事务

    private ResourceCategoryRule rule(long id, Long companyId, String status, int versionNo) {
        ResourceCategoryRule rule = new ResourceCategoryRule();
        rule.setId(id);
        rule.setCategoryId(5L);
        rule.setRuleCode("RULE-" + id);
        rule.setRuleName("规则" + id);
        rule.setRuleType(ResourceRuleConstants.RULE_TYPE_ALLOCATION);
        rule.setScopeType(companyId == null ? "GROUP" : "COMPANY");
        rule.setCompanyId(companyId);
        rule.setPriorityLevel(ResourceRuleConstants.DEFAULT_PRIORITY);
        rule.setRuleConfig("{\"limit\":1}");
        rule.setVersionNo(versionNo);
        rule.setStatus(status);
        return rule;
    }

    private ResourceCategoryRuleHistory ruleHistory(int versionNo, String before, String after, String reason) {
        ResourceCategoryRuleHistory history = new ResourceCategoryRuleHistory();
        history.setCategoryId(5L);
        history.setVersionNo(versionNo);
        history.setBeforeConfig(before);
        history.setAfterConfig(after);
        history.setChangeReason(reason);
        return history;
    }

    @Test
    void ruleCreate_persistsHistoryAndIdempotencyForGroupRule() {
        ResourceCategoryRule rule = rule(200L, null, ResourceRuleConstants.STATUS_DRAFT, 1);
        ResourceCategoryRuleHistory history = ruleHistory(1, null, "{\"limit\":1}", "创建规则");

        Long result = ruleTxService.create(rule, history, operator, "k", "fp");

        assertEquals(200L, result);
        verify(ruleMapper).insert(rule);
        assertNotNull(rule.getCreatedAt());
        verify(historyMapper).insert(history);
        assertEquals(200L, history.getRuleId());
        assertEquals(5L, history.getCategoryId());
        assertEquals(1, history.getVersionNo());
        assertEquals(2L, history.getOperatorId());
        assertNotNull(history.getOperatedAt());
        assertNotNull(history.getCreatedAt());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard).record(eq(ResourceRuleConstants.BIZ_RULE), eq("k"), eq("fp"),
                eq(200L), isNull(), eq(2L));
    }

    @Test
    void ruleCreate_logsAuditForCompanyRule() {
        ResourceCategoryRule rule = rule(201L, 3L, ResourceRuleConstants.STATUS_DRAFT, 1);
        ResourceCategoryRuleHistory history = ruleHistory(1, null, "{\"limit\":1}", "创建规则");

        ruleTxService.create(rule, history, operator, "k", "fp");

        verify(auditTrail).logStatus(eq(3L), eq(ResourceRuleConstants.BIZ_RULE), eq(201L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq(ResourceRuleConstants.STATUS_DRAFT),
                eq(ResourceRuleConstants.ACTION_CREATE), eq(operator), eq("创建规则"));
        verify(idempotencyGuard).record(eq(ResourceRuleConstants.BIZ_RULE), eq("k"), eq("fp"),
                eq(201L), eq(3L), eq(2L));
    }

    @Test
    void ruleCreate_translatesDuplicateKeyException() {
        ResourceCategoryRule rule = rule(202L, null, ResourceRuleConstants.STATUS_DRAFT, 1);
        when(ruleMapper.insert(any(ResourceCategoryRule.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> ruleTxService.create(rule, ruleHistory(1, null, "{\"limit\":1}", "创建规则"),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("同一分类下规则编码已存在"));
        verify(historyMapper, never()).insert(any(ResourceCategoryRuleHistory.class));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void ruleUpdate_rejectsStaleVersion() {
        ResourceCategoryRule current = rule(203L, 2L, ResourceRuleConstants.STATUS_DRAFT, 1);
        ResourceCategoryRule patch = rule(203L, 2L, ResourceRuleConstants.STATUS_DRAFT, 2);
        when(ruleMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> ruleTxService.update(current, patch, ruleHistory(2, "{\"limit\":1}", "{\"limit\":2}", "调整上限"),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源分类业务规则已被他人修改或删除"));
        verify(historyMapper, never()).insert(any(ResourceCategoryRuleHistory.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void ruleUpdate_persistsHistoryAuditAndIdempotency() {
        ResourceCategoryRule current = rule(204L, 2L, ResourceRuleConstants.STATUS_DRAFT, 1);
        ResourceCategoryRule patch = rule(204L, 2L, ResourceRuleConstants.STATUS_DRAFT, 2);
        ResourceCategoryRuleHistory history = ruleHistory(2, "{\"limit\":1}", "{\"limit\":2}", "调整上限");
        when(ruleMapper.update(any(), any())).thenReturn(1);

        ruleTxService.update(current, patch, history, operator, "k", "fp");

        verify(historyMapper).insert(history);
        assertEquals(204L, history.getRuleId());
        assertEquals(5L, history.getCategoryId());
        assertEquals(2, history.getVersionNo());
        assertEquals(2L, history.getOperatorId());
        verify(auditTrail).logStatus(eq(2L), eq(ResourceRuleConstants.BIZ_RULE), eq(204L),
                eq(StatusLog.DIM_BUSINESS), eq(ResourceRuleConstants.STATUS_DRAFT),
                eq(ResourceRuleConstants.STATUS_DRAFT), eq(ResourceRuleConstants.ACTION_UPDATE),
                eq(operator), eq("调整上限"));
        verify(idempotencyGuard).record(eq(ResourceRuleConstants.BIZ_RULE), eq("k"), eq("fp"),
                eq(204L), eq(2L), eq(2L));
    }

    @Test
    void ruleTransition_rejectsStaleVersion() {
        ResourceCategoryRule current = rule(205L, null, ResourceRuleConstants.STATUS_DRAFT, 1);
        ResourceCategoryRule patch = rule(205L, null, ResourceRuleConstants.STATUS_ACTIVE, 2);
        when(ruleMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> ruleTxService.transition(current, patch,
                        ruleHistory(2, "{\"limit\":1}", "{\"limit\":1}", "启用规则"),
                        ResourceRuleConstants.ACTION_ACTIVATE, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源分类业务规则已被他人修改或删除"));
        verify(historyMapper, never()).insert(any(ResourceCategoryRuleHistory.class));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void ruleTransition_fillsReviewedAtAndSkipsAuditForGroupRule() {
        ResourceCategoryRule current = rule(206L, null, ResourceRuleConstants.STATUS_DRAFT, 1);
        ResourceCategoryRule patch = rule(206L, null, ResourceRuleConstants.STATUS_ACTIVE, 2);
        ResourceCategoryRuleHistory history = ruleHistory(2, "{\"limit\":1}", "{\"limit\":1}", "启用规则");
        history.setReviewerId(2L);
        history.setReviewResult(ResourceRuleConstants.REVIEW_APPROVED);
        when(ruleMapper.update(any(), any())).thenReturn(1);

        ruleTxService.transition(current, patch, history, ResourceRuleConstants.ACTION_ACTIVATE,
                operator, "k", "fp");

        verify(historyMapper).insert(history);
        assertEquals(206L, history.getRuleId());
        assertEquals(2, history.getVersionNo());
        assertEquals(2L, history.getOperatorId());
        assertNotNull(history.getReviewedAt());
        assertEquals(ResourceRuleConstants.REVIEW_APPROVED, history.getReviewResult());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard).record(eq(ResourceRuleConstants.BIZ_RULE), eq("k"), eq("fp"),
                eq(206L), isNull(), eq(2L));
    }

    // ------------------------------------------------------------ 属性模板写事务

    private ResourceAttributeTemplate template(long id, Long companyId) {
        ResourceAttributeTemplate template = new ResourceAttributeTemplate();
        template.setId(id);
        template.setTemplateCode("TPL-" + id);
        template.setTemplateName("模板" + id);
        template.setScopeType(companyId == null ? "GROUP" : "COMPANY");
        template.setCompanyId(companyId);
        template.setStatus(ResourceAttributeConstants.TEMPLATE_STATUS_DRAFT);
        template.setVersionNo(1);
        return template;
    }

    @Test
    void templateCreate_translatesDuplicateCodeException() {
        when(templateMapper.insert(any(ResourceAttributeTemplate.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> templateTxService.create(template(300L, null), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("属性模板编码已存在"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void templateCreate_persistsAndAuditsCompanyTemplate() {
        ResourceAttributeTemplate template = template(301L, 4L);

        Long result = templateTxService.create(template, operator, "k", "fp");

        assertEquals(301L, result);
        verify(templateMapper).insert(template);
        assertNotNull(template.getCreatedAt());
        assertNotNull(template.getUpdatedAt());
        verify(auditTrail).logStatus(eq(4L), eq(ResourceAttributeConstants.BIZ_TEMPLATE), eq(301L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq(ResourceAttributeConstants.TEMPLATE_STATUS_DRAFT),
                eq(ResourceAttributeConstants.ACTION_CREATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(ResourceAttributeConstants.BIZ_TEMPLATE), eq("k"), eq("fp"),
                eq(301L), eq(4L), eq(2L));
    }

    @Test
    void templateUpdate_rejectsStaleVersion() {
        ResourceAttributeTemplate current = template(302L, 4L);
        ResourceAttributeTemplate patch = template(302L, 4L);
        patch.setVersionNo(2);
        when(templateMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> templateTxService.update(current, patch, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源属性模板已被他人修改或删除"));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void templateTransition_persistsAndAudits() {
        ResourceAttributeTemplate current = template(303L, 4L);
        ResourceAttributeTemplate patch = template(303L, 4L);
        patch.setStatus(ResourceAttributeConstants.TEMPLATE_STATUS_ACTIVE);
        when(templateMapper.update(any(), any())).thenReturn(1);

        templateTxService.transition(4L, current, patch, ResourceAttributeConstants.ACTION_ACTIVATE,
                "启用模板", operator, "k", "fp");

        verify(templateMapper).update(any(), any());
        verify(auditTrail).logStatus(eq(4L), eq(ResourceAttributeConstants.BIZ_TEMPLATE), eq(303L),
                eq(StatusLog.DIM_BUSINESS), eq(ResourceAttributeConstants.TEMPLATE_STATUS_DRAFT),
                eq(ResourceAttributeConstants.TEMPLATE_STATUS_ACTIVE),
                eq(ResourceAttributeConstants.ACTION_ACTIVATE), eq(operator), eq("启用模板"));
        verify(idempotencyGuard).record(eq(ResourceAttributeConstants.BIZ_TEMPLATE), eq("k"), eq("fp"),
                eq(303L), eq(4L), eq(2L));
    }

    // ------------------------------------------------------------ 属性字段写事务

    private ResourceAttributeField field(long id, String status) {
        ResourceAttributeField field = new ResourceAttributeField();
        field.setId(id);
        field.setTemplateId(5L);
        field.setFieldCode("FIELD-" + id);
        field.setFieldName("字段" + id);
        field.setFieldType(ResourceAttributeConstants.FIELD_TYPE_TEXT);
        field.setIsRequired(0);
        field.setIsSearchable(0);
        field.setIsVisible(1);
        field.setSortOrder(1);
        field.setStatus(status);
        return field;
    }

    @Test
    void fieldCreate_translatesDuplicateCodeException() {
        when(fieldMapper.insert(any(ResourceAttributeField.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fieldTxService.create(null, field(310L, ResourceAttributeConstants.STATUS_ACTIVE),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("属性编码已存在"));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void fieldCreate_auditsCompanyTemplateFieldAndRecordsIdempotency() {
        ResourceAttributeField field = field(311L, ResourceAttributeConstants.STATUS_ACTIVE);

        Long result = fieldTxService.create(4L, field, operator, "k", "fp");

        assertEquals(311L, result);
        verify(fieldMapper).insert(field);
        assertNotNull(field.getCreatedAt());
        verify(auditTrail).logStatus(eq(4L), eq(ResourceAttributeConstants.BIZ_FIELD), eq(311L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq(ResourceAttributeConstants.STATUS_ACTIVE),
                eq(ResourceAttributeConstants.ACTION_CREATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(ResourceAttributeConstants.BIZ_FIELD), eq("k"), eq("fp"),
                eq(311L), eq(4L), eq(2L));
    }

    @Test
    void fieldTransition_rejectsStaleVersion() {
        ResourceAttributeField current = field(312L, ResourceAttributeConstants.STATUS_ACTIVE);
        ResourceAttributeField patch = field(312L, ResourceAttributeConstants.STATUS_DISABLED);
        when(fieldMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fieldTxService.transition(4L, current, patch, "停用字段", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源属性字段已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void fieldTransition_skipsAuditForGroupTemplate() {
        ResourceAttributeField current = field(313L, ResourceAttributeConstants.STATUS_ACTIVE);
        ResourceAttributeField patch = field(313L, ResourceAttributeConstants.STATUS_DISABLED);
        when(fieldMapper.update(any(), any())).thenReturn(1);

        fieldTxService.transition(null, current, patch, "停用字段", operator, "k", "fp");

        verify(fieldMapper).update(any(), any());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard).record(eq(ResourceAttributeConstants.BIZ_FIELD), eq("k"), eq("fp"),
                eq(313L), isNull(), eq(2L));
    }

    // ------------------------------------------------------------ 分类模板绑定写事务

    private ResourceCategoryTemplate binding(long id, String status) {
        ResourceCategoryTemplate binding = new ResourceCategoryTemplate();
        binding.setId(id);
        binding.setCategoryId(5L);
        binding.setTemplateId(6L);
        binding.setBindingScope(ResourceAttributeConstants.DEFAULT_BINDING_SCOPE);
        binding.setSortOrder(1);
        binding.setStatus(status);
        return binding;
    }

    @Test
    void bindingCreate_translatesDuplicateKeyException() {
        when(bindingMapper.insert(any(ResourceCategoryTemplate.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> bindingTxService.create(null, binding(320L, ResourceAttributeConstants.STATUS_ACTIVE),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("该分类已绑定该属性模板"));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void bindingCreate_auditsCompanyBinding() {
        ResourceCategoryTemplate binding = binding(321L, ResourceAttributeConstants.STATUS_ACTIVE);

        Long result = bindingTxService.create(1L, binding, operator, "k", "fp");

        assertEquals("321", String.valueOf(result));
        verify(bindingMapper).insert(binding);
        assertNotNull(binding.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(ResourceAttributeConstants.BIZ_CATEGORY_TEMPLATE), eq(321L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq(ResourceAttributeConstants.STATUS_ACTIVE),
                eq(ResourceAttributeConstants.ACTION_CREATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(ResourceAttributeConstants.BIZ_CATEGORY_TEMPLATE), eq("k"),
                eq("fp"), eq(321L), eq(1L), eq(2L));
    }

    @Test
    void bindingUpdate_rejectsStaleVersion() {
        ResourceCategoryTemplate current = binding(322L, ResourceAttributeConstants.STATUS_ACTIVE);
        ResourceCategoryTemplate patch = binding(322L, ResourceAttributeConstants.STATUS_ACTIVE);
        when(bindingMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> bindingTxService.update(null, current, patch, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源分类属性模板绑定已被他人修改或删除"));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void bindingUpdate_skipsAuditForGroupCategory() {
        ResourceCategoryTemplate current = binding(323L, ResourceAttributeConstants.STATUS_ACTIVE);
        ResourceCategoryTemplate patch = binding(323L, ResourceAttributeConstants.STATUS_ACTIVE);
        patch.setSortOrder(4);
        when(bindingMapper.update(any(), any())).thenReturn(1);

        bindingTxService.update(null, current, patch, operator, "k", "fp");

        verify(bindingMapper).update(any(), any());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard).record(eq(ResourceAttributeConstants.BIZ_CATEGORY_TEMPLATE), eq("k"),
                eq("fp"), eq(323L), isNull(), eq(2L));
    }

    // ------------------------------------------------------------ 分类专属属性写事务

    private ResourceCategoryAttribute attribute(long id, String status) {
        ResourceCategoryAttribute attribute = new ResourceCategoryAttribute();
        attribute.setId(id);
        attribute.setCategoryId(5L);
        attribute.setFieldCode("ATTR-" + id);
        attribute.setFieldName("属性" + id);
        attribute.setFieldType(ResourceAttributeConstants.FIELD_TYPE_TEXT);
        attribute.setIsRequired(0);
        attribute.setIsVisible(1);
        attribute.setPriorityLevel(ResourceAttributeConstants.DEFAULT_PRIORITY);
        attribute.setVersionNo(1);
        attribute.setStatus(status);
        return attribute;
    }

    @Test
    void attributeCreate_translatesDuplicateCodeException() {
        when(attributeMapper.insert(any(ResourceCategoryAttribute.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> attributeTxService.create(null, attribute(330L, ResourceAttributeConstants.STATUS_ACTIVE),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("该分类下属性编码已存在"));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void attributeUpdate_rejectsStaleVersion() {
        ResourceCategoryAttribute current = attribute(331L, ResourceAttributeConstants.STATUS_ACTIVE);
        ResourceCategoryAttribute patch = attribute(331L, ResourceAttributeConstants.STATUS_ACTIVE);
        patch.setVersionNo(2);
        when(attributeMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> attributeTxService.update(5L, current, patch, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源分类专属属性已被他人修改或删除"));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void attributeTransition_auditsAndRecordsIdempotency() {
        ResourceCategoryAttribute current = attribute(332L, ResourceAttributeConstants.STATUS_ACTIVE);
        ResourceCategoryAttribute patch = attribute(332L, ResourceAttributeConstants.STATUS_DISABLED);
        when(attributeMapper.update(any(), any())).thenReturn(1);

        attributeTxService.transition(5L, current, patch, "停用属性", operator, "k", "fp");

        verify(attributeMapper).update(any(), any());
        verify(auditTrail).logStatus(eq(5L), eq(ResourceAttributeConstants.BIZ_CATEGORY_ATTRIBUTE), eq(332L),
                eq(StatusLog.DIM_BUSINESS), eq(ResourceAttributeConstants.STATUS_ACTIVE),
                eq(ResourceAttributeConstants.STATUS_DISABLED), eq(ResourceAttributeConstants.ACTION_STATUS),
                eq(operator), eq("停用属性"));
        verify(idempotencyGuard).record(eq(ResourceAttributeConstants.BIZ_CATEGORY_ATTRIBUTE), eq("k"),
                eq("fp"), eq(332L), eq(5L), eq(2L));
    }
}
