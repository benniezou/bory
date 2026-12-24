package com.bory.fms.gl.service.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.StringUtils;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.base.domain.CashFlowItem;
import com.bory.fms.gl.domain.GlSubject;
import com.bory.fms.gl.domain.GlVoucherRule;
import com.bory.fms.gl.domain.GlVoucherTemplate;
import com.bory.fms.gl.domain.dto.VoucherTemplateSaveRequest;
import com.bory.fms.base.mapper.CashFlowItemMapper;
import com.bory.fms.gl.mapper.GlSubjectMapper;
import com.bory.fms.gl.mapper.GlVoucherRuleMapper;
import com.bory.fms.gl.mapper.GlVoucherTemplateMapper;
import com.bory.fms.gl.service.IVoucherTemplateService;
import com.bory.fms.support.AuditSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VoucherTemplateServiceImpl implements IVoucherTemplateService
{
    private final GlVoucherTemplateMapper templateMapper;
    private final GlVoucherRuleMapper ruleMapper;
    private final GlSubjectMapper subjectMapper;
    private final CashFlowItemMapper cashFlowItemMapper;

    public VoucherTemplateServiceImpl(GlVoucherTemplateMapper templateMapper,
            GlVoucherRuleMapper ruleMapper, GlSubjectMapper subjectMapper,
            CashFlowItemMapper cashFlowItemMapper)
    {
        this.templateMapper = templateMapper;
        this.ruleMapper = ruleMapper;
        this.subjectMapper = subjectMapper;
        this.cashFlowItemMapper = cashFlowItemMapper;
    }

    @Override
    public IPage<GlVoucherTemplate> selectPage(Page<GlVoucherTemplate> page, GlVoucherTemplate query)
    {
        return templateMapper.selectPage(page, new LambdaQueryWrapper<GlVoucherTemplate>()
                .like(StringUtils.isNotEmpty(query.getTemplateCode()), GlVoucherTemplate::getTemplateCode,
                        query.getTemplateCode())
                .like(StringUtils.isNotEmpty(query.getTemplateName()), GlVoucherTemplate::getTemplateName,
                        query.getTemplateName())
                .eq(StringUtils.isNotEmpty(query.getSourceSystem()), GlVoucherTemplate::getSourceSystem,
                        query.getSourceSystem())
                .eq(StringUtils.isNotEmpty(query.getSourceType()), GlVoucherTemplate::getSourceType,
                        query.getSourceType())
                .eq(query.getEnabled() != null, GlVoucherTemplate::getEnabled, query.getEnabled())
                .orderByAsc(GlVoucherTemplate::getTemplateCode));
    }

    @Override
    public GlVoucherTemplate selectDetail(Long id)
    {
        GlVoucherTemplate template = id == null ? null : templateMapper.selectById(id);
        if (template == null)
        {
            throw new ServiceException("凭证模板不存在或已被删除");
        }
        List<GlVoucherRule> rules = ruleMapper.selectList(new LambdaQueryWrapper<GlVoucherRule>()
                .eq(GlVoucherRule::getTemplateId, id)
                .orderByAsc(GlVoucherRule::getLineNo));
        for (GlVoucherRule rule : rules)
        {
            GlSubject subject = subjectMapper.selectById(rule.getSubjectId());
            if (subject != null)
            {
                rule.setSubjectCode(subject.getSubjectCode());
                rule.setSubjectName(subject.getSubjectName());
            }
        }
        template.setRules(rules);
        return template;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(VoucherTemplateSaveRequest request)
    {
        validateHeader(request, null);
        GlVoucherTemplate template = new GlVoucherTemplate();
        applyHeader(template, request);
        template.setIsDeleted(0);
        AuditSupport.stampCreate(template);
        templateMapper.insert(template);
        saveRules(template.getId(), request.getRules());
        return template.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(VoucherTemplateSaveRequest request)
    {
        if (request == null || request.getId() == null)
        {
            throw new ServiceException("凭证模板主键不能为空");
        }
        OptimisticLockUtils.requireVersion(request.getVersion(), "凭证模板");
        GlVoucherTemplate existing = templateMapper.selectById(request.getId());
        if (existing == null)
        {
            throw new ServiceException("凭证模板不存在或已被删除");
        }
        validateHeader(request, request.getId());
        GlVoucherTemplate template = new GlVoucherTemplate();
        template.setId(request.getId());
        applyHeader(template, request);
        template.setVersion(request.getVersion());
        AuditSupport.stampUpdate(template);
        OptimisticLockUtils.checkUpdated(templateMapper.updateById(template), "凭证模板");
        ruleMapper.delete(new LambdaQueryWrapper<GlVoucherRule>()
                .eq(GlVoucherRule::getTemplateId, request.getId()));
        saveRules(request.getId(), request.getRules());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id)
    {
        if (id == null || templateMapper.selectById(id) == null)
        {
            return;
        }
        ruleMapper.delete(new LambdaQueryWrapper<GlVoucherRule>()
                .eq(GlVoucherRule::getTemplateId, id));
        templateMapper.deleteById(id);
    }

    private void validateHeader(VoucherTemplateSaveRequest request, Long excludeId)
    {
        if (request == null)
        {
            throw new ServiceException("请求不能为空");
        }
        if (StringUtils.isEmpty(request.getTemplateCode()))
        {
            throw new ServiceException("模板编码不能为空");
        }
        if (StringUtils.isEmpty(request.getTemplateName()))
        {
            throw new ServiceException("模板名称不能为空");
        }
        Long duplicated = templateMapper.selectCount(new LambdaQueryWrapper<GlVoucherTemplate>()
                .eq(GlVoucherTemplate::getTemplateCode, request.getTemplateCode().trim())
                .ne(excludeId != null, GlVoucherTemplate::getId, excludeId));
        if (duplicated != null && duplicated > 0)
        {
            throw new ServiceException(String.format("模板编码【%s】已存在", request.getTemplateCode()));
        }
    }

    private void applyHeader(GlVoucherTemplate template, VoucherTemplateSaveRequest request)
    {
        template.setTemplateCode(request.getTemplateCode().trim());
        template.setTemplateName(request.getTemplateName());
        template.setSourceSystem(request.getSourceSystem());
        template.setSourceType(request.getSourceType());
        template.setEnabled(request.getEnabled() == null ? 1 : request.getEnabled());
    }

    private void saveRules(Long templateId, List<VoucherTemplateSaveRequest.Rule> rules)
    {
        List<VoucherTemplateSaveRequest.Rule> safeRules = rules == null ? List.of() : rules;
        Set<Integer> seenLines = new HashSet<>();
        for (VoucherTemplateSaveRequest.Rule rule : safeRules)
        {
            if (rule == null || rule.getLineNo() == null || rule.getLineNo() <= 0)
            {
                throw new ServiceException("模板分录行号必须为正整数");
            }
            if (!seenLines.add(rule.getLineNo()))
            {
                throw new ServiceException(String.format("模板分录行号 %d 重复", rule.getLineNo()));
            }
            if (!FinanceConstants.DIRECTIONS.contains(rule.getDirection()))
            {
                throw new ServiceException(String.format("第 %d 行方向只能是 DEBIT 或 CREDIT", rule.getLineNo()));
            }
            if (StringUtils.isEmpty(rule.getAmountExpression()))
            {
                throw new ServiceException(String.format("第 %d 行取数表达式不能为空", rule.getLineNo()));
            }
            GlSubject subject = rule.getSubjectId() == null ? null : subjectMapper.selectById(rule.getSubjectId());
            if (subject == null)
            {
                throw new ServiceException(String.format("第 %d 行科目不存在", rule.getLineNo()));
            }
            if (!Integer.valueOf(1).equals(subject.getIsLeaf()))
            {
                throw new ServiceException(String.format("第 %d 行科目【%s】不是末级科目", rule.getLineNo(),
                        subject.getSubjectCode()));
            }
            if (rule.getCashFlowItemId() != null)
            {
                CashFlowItem item = cashFlowItemMapper.selectById(rule.getCashFlowItemId());
                if (item == null)
                {
                    throw new ServiceException(String.format("第 %d 行现金流量项目不存在", rule.getLineNo()));
                }
                if (!Integer.valueOf(1).equals(item.getEnabled()))
                {
                    throw new ServiceException(String.format("第 %d 行现金流量项目【%s】已停用",
                            rule.getLineNo(), item.getItemName()));
                }
            }
            GlVoucherRule entity = new GlVoucherRule();
            entity.setTemplateId(templateId);
            entity.setLineNo(rule.getLineNo());
            entity.setSubjectId(rule.getSubjectId());
            entity.setDirection(rule.getDirection());
            entity.setAmountExpression(rule.getAmountExpression());
            entity.setSummaryTemplate(rule.getSummaryTemplate());
            entity.setCashFlowItemId(rule.getCashFlowItemId());
            entity.setIsDeleted(0);
            AuditSupport.stampCreate(entity);
            ruleMapper.insert(entity);
        }
    }
}
