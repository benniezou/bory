package com.bory.fms.gl.service.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.StringUtils;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.base.domain.AuxiliaryType;
import com.bory.fms.gl.domain.GlBalance;
import com.bory.fms.gl.domain.GlLedger;
import com.bory.fms.gl.domain.GlSubject;
import com.bory.fms.gl.domain.GlSubjectAuxRule;
import com.bory.fms.gl.domain.GlVoucherLine;
import com.bory.fms.gl.domain.dto.SubjectAuxRuleSaveRequest;
import com.bory.fms.base.mapper.AuxiliaryTypeMapper;
import com.bory.fms.gl.mapper.GlBalanceMapper;
import com.bory.fms.gl.mapper.GlLedgerMapper;
import com.bory.fms.gl.mapper.GlSubjectAuxRuleMapper;
import com.bory.fms.gl.mapper.GlSubjectMapper;
import com.bory.fms.gl.mapper.GlVoucherLineMapper;
import com.bory.fms.gl.service.ISubjectService;
import com.bory.fms.support.AuditSupport;
import com.bory.fms.gl.support.SubjectTreeUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubjectServiceImpl implements ISubjectService
{
    private final GlSubjectMapper subjectMapper;
    private final GlSubjectAuxRuleMapper auxRuleMapper;
    private final AuxiliaryTypeMapper auxiliaryTypeMapper;
    private final GlVoucherLineMapper voucherLineMapper;
    private final GlLedgerMapper ledgerMapper;
    private final GlBalanceMapper balanceMapper;

    public SubjectServiceImpl(GlSubjectMapper subjectMapper, GlSubjectAuxRuleMapper auxRuleMapper,
            AuxiliaryTypeMapper auxiliaryTypeMapper, GlVoucherLineMapper voucherLineMapper,
            GlLedgerMapper ledgerMapper, GlBalanceMapper balanceMapper)
    {
        this.subjectMapper = subjectMapper;
        this.auxRuleMapper = auxRuleMapper;
        this.auxiliaryTypeMapper = auxiliaryTypeMapper;
        this.voucherLineMapper = voucherLineMapper;
        this.ledgerMapper = ledgerMapper;
        this.balanceMapper = balanceMapper;
    }

    @Override
    public List<GlSubject> selectAll(boolean enabledOnly)
    {
        return subjectMapper.selectList(new LambdaQueryWrapper<GlSubject>()
                .eq(enabledOnly, GlSubject::getEnabled, 1)
                .orderByAsc(GlSubject::getSubjectCode));
    }

    @Override
    public List<GlSubject> selectTree(boolean enabledOnly)
    {
        return SubjectTreeUtils.buildTree(selectAll(enabledOnly));
    }

    @Override
    public GlSubject selectById(Long id)
    {
        GlSubject subject = id == null ? null : subjectMapper.selectById(id);
        if (subject == null)
        {
            throw new ServiceException("会计科目不存在或已被删除");
        }
        return subject;
    }

    @Override
    public GlSubject requireEnabledLeaf(Long id)
    {
        GlSubject subject = selectById(id);
        if (!Integer.valueOf(1).equals(subject.getEnabled()))
        {
            throw new ServiceException(String.format("科目【%s %s】已停用，不能继续使用",
                    subject.getSubjectCode(), subject.getSubjectName()));
        }
        if (!Integer.valueOf(1).equals(subject.getIsLeaf()))
        {
            throw new ServiceException(String.format("科目【%s %s】不是末级科目，凭证分录只能使用末级科目",
                    subject.getSubjectCode(), subject.getSubjectName()));
        }
        return subject;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(GlSubject subject)
    {
        if (StringUtils.isEmpty(subject.getSubjectCode()))
        {
            throw new ServiceException("科目编码不能为空");
        }
        if (StringUtils.isEmpty(subject.getSubjectName()))
        {
            throw new ServiceException("科目名称不能为空");
        }
        if (!FinanceConstants.SUBJECT_CATEGORIES.contains(subject.getSubjectCategory()))
        {
            throw new ServiceException("科目类别不合法");
        }
        if (!FinanceConstants.DIRECTIONS.contains(subject.getBalanceDirection()))
        {
            throw new ServiceException("余额方向只能是 DEBIT 或 CREDIT");
        }
        GlSubject parent = null;
        if (subject.getParentId() != null)
        {
            parent = selectById(subject.getParentId());
            if (!parent.getSubjectCategory().equals(subject.getSubjectCategory()))
            {
                throw new ServiceException("明细科目类别必须与上级科目一致");
            }
            if (!parent.getBalanceDirection().equals(subject.getBalanceDirection()))
            {
                throw new ServiceException("明细科目余额方向必须与上级科目一致");
            }
            subject.setLevelNo(parent.getLevelNo() == null ? 2 : parent.getLevelNo() + 1);
        }
        else
        {
            subject.setLevelNo(1);
        }
        ensureCodeUnique(subject.getSubjectCode().trim(), null);
        subject.setId(null);
        subject.setSubjectCode(subject.getSubjectCode().trim());
        subject.setIsLeaf(1);
        subject.setIsDeleted(0);
        subject.setEnabled(subject.getEnabled() == null ? 1 : subject.getEnabled());
        normalizeFlags(subject);
        AuditSupport.stampCreate(subject);
        subjectMapper.insert(subject);
        if (parent != null && !Integer.valueOf(0).equals(parent.getIsLeaf()))
        {
            GlSubject update = new GlSubject();
            update.setId(parent.getId());
            update.setIsLeaf(0);
            update.setVersion(parent.getVersion());
            AuditSupport.stampUpdate(update);
            subjectMapper.updateById(update);
        }
        return subject.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(GlSubject subject)
    {
        if (subject == null || subject.getId() == null)
        {
            throw new ServiceException("科目主键不能为空");
        }
        OptimisticLockUtils.requireVersion(subject.getVersion(), "会计科目");
        GlSubject existing = selectById(subject.getId());
        if (subject.getParentId() != null && !subject.getParentId().equals(existing.getParentId()))
        {
            throw new ServiceException("不支持调整科目的上级科目，请新增明细科目");
        }
        if (StringUtils.isEmpty(subject.getSubjectCode()))
        {
            throw new ServiceException("科目编码不能为空");
        }
        if (StringUtils.isEmpty(subject.getSubjectName()))
        {
            throw new ServiceException("科目名称不能为空");
        }
        boolean categoryChanged = !existing.getSubjectCategory().equals(subject.getSubjectCategory());
        boolean directionChanged = !existing.getBalanceDirection().equals(subject.getBalanceDirection());
        if (categoryChanged || directionChanged)
        {
            if (hasUsage(subject.getId()))
            {
                throw new ServiceException("科目已有凭证或余额数据，不允许修改科目类别与余额方向");
            }
            if (!FinanceConstants.SUBJECT_CATEGORIES.contains(subject.getSubjectCategory())
                    || !FinanceConstants.DIRECTIONS.contains(subject.getBalanceDirection()))
            {
                throw new ServiceException("科目类别或余额方向不合法");
            }
        }
        ensureCodeUnique(subject.getSubjectCode().trim(), subject.getId());
        subject.setSubjectCode(subject.getSubjectCode().trim());
        subject.setParentId(existing.getParentId());
        subject.setLevelNo(existing.getLevelNo());
        subject.setIsLeaf(existing.getIsLeaf());
        normalizeFlags(subject);
        AuditSupport.stampUpdate(subject);
        OptimisticLockUtils.checkUpdated(subjectMapper.updateById(subject), "会计科目");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id)
    {
        GlSubject subject = selectById(id);
        Long children = subjectMapper.selectCount(new LambdaQueryWrapper<GlSubject>()
                .eq(GlSubject::getParentId, id));
        if (children != null && children > 0)
        {
            throw new ServiceException(String.format("科目【%s %s】下仍有明细科目，不能删除",
                    subject.getSubjectCode(), subject.getSubjectName()));
        }
        if (hasUsage(id))
        {
            throw new ServiceException(String.format("科目【%s %s】已被凭证或余额数据引用，不能删除，可改为停用",
                    subject.getSubjectCode(), subject.getSubjectName()));
        }
        auxRuleMapper.delete(new LambdaQueryWrapper<GlSubjectAuxRule>()
                .eq(GlSubjectAuxRule::getSubjectId, id));
        subjectMapper.deleteById(id);
        if (subject.getParentId() != null)
        {
            Long siblings = subjectMapper.selectCount(new LambdaQueryWrapper<GlSubject>()
                    .eq(GlSubject::getParentId, subject.getParentId()));
            if (siblings != null && siblings == 0)
            {
                GlSubject parent = subjectMapper.selectById(subject.getParentId());
                if (parent != null)
                {
                    GlSubject update = new GlSubject();
                    update.setId(parent.getId());
                    update.setIsLeaf(1);
                    update.setVersion(parent.getVersion());
                    AuditSupport.stampUpdate(update);
                    subjectMapper.updateById(update);
                }
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateEnabled(Long id, Integer enabled)
    {
        GlSubject subject = selectById(id);
        if (enabled == null || (enabled != 0 && enabled != 1))
        {
            throw new ServiceException("启用状态只能是 0 或 1");
        }
        GlSubject update = new GlSubject();
        update.setId(subject.getId());
        update.setEnabled(enabled);
        update.setVersion(subject.getVersion());
        AuditSupport.stampUpdate(update);
        OptimisticLockUtils.checkUpdated(subjectMapper.updateById(update), "会计科目");
    }

    @Override
    public List<GlSubjectAuxRule> selectAuxRules(Long subjectId)
    {
        List<GlSubjectAuxRule> rules = auxRuleMapper.selectList(new LambdaQueryWrapper<GlSubjectAuxRule>()
                .eq(GlSubjectAuxRule::getSubjectId, subjectId)
                .orderByAsc(GlSubjectAuxRule::getId));
        List<AuxiliaryType> types = auxiliaryTypeMapper.selectList(null);
        List<AuxiliaryType> safeTypes = new ArrayList<>(types);
        for (GlSubjectAuxRule rule : rules)
        {
            safeTypes.stream()
                    .filter(type -> type.getId().equals(rule.getAuxiliaryTypeId()))
                    .findFirst()
                    .ifPresent(type -> {
                        rule.setTypeCode(type.getTypeCode());
                        rule.setTypeName(type.getTypeName());
                    });
        }
        return rules;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveAuxRules(Long subjectId, List<SubjectAuxRuleSaveRequest.Item> rules)
    {
        GlSubject subject = selectById(subjectId);
        if (!Integer.valueOf(1).equals(subject.getIsLeaf()))
        {
            throw new ServiceException("只有末级科目可以配置辅助核算规则");
        }
        List<SubjectAuxRuleSaveRequest.Item> safeRules = rules == null ? List.of() : rules;
        Set<Long> seen = new HashSet<>();
        for (SubjectAuxRuleSaveRequest.Item item : safeRules)
        {
            if (item == null || item.getAuxiliaryTypeId() == null)
            {
                throw new ServiceException("辅助核算类型不能为空");
            }
            if (!seen.add(item.getAuxiliaryTypeId()))
            {
                throw new ServiceException("同一辅助核算类型不能重复配置");
            }
            AuxiliaryType type = auxiliaryTypeMapper.selectById(item.getAuxiliaryTypeId());
            if (type == null)
            {
                throw new ServiceException("辅助核算类型不存在或已被删除");
            }
            if (item.getRequiredFlag() != null && item.getRequiredFlag() != 0 && item.getRequiredFlag() != 1)
            {
                throw new ServiceException("必填标志只能是 0 或 1");
            }
        }
        auxRuleMapper.delete(new LambdaQueryWrapper<GlSubjectAuxRule>()
                .eq(GlSubjectAuxRule::getSubjectId, subjectId));
        for (SubjectAuxRuleSaveRequest.Item item : safeRules)
        {
            GlSubjectAuxRule rule = new GlSubjectAuxRule();
            rule.setSubjectId(subjectId);
            rule.setAuxiliaryTypeId(item.getAuxiliaryTypeId());
            rule.setRequiredFlag(item.getRequiredFlag() == null ? 0 : item.getRequiredFlag());
            rule.setIsDeleted(0);
            AuditSupport.stampCreate(rule);
            auxRuleMapper.insert(rule);
        }
        GlSubject update = new GlSubject();
        update.setId(subject.getId());
        update.setAuxiliaryCheck(safeRules.isEmpty() ? 0 : 1);
        update.setVersion(subject.getVersion());
        AuditSupport.stampUpdate(update);
        OptimisticLockUtils.checkUpdated(subjectMapper.updateById(update), "会计科目");
    }

    private void ensureCodeUnique(String subjectCode, Long excludeId)
    {
        Long duplicated = subjectMapper.selectCount(new LambdaQueryWrapper<GlSubject>()
                .eq(GlSubject::getSubjectCode, subjectCode)
                .ne(excludeId != null, GlSubject::getId, excludeId));
        if (duplicated != null && duplicated > 0)
        {
            throw new ServiceException(String.format("科目编码【%s】已存在", subjectCode));
        }
    }

    private boolean hasUsage(Long subjectId)
    {
        Long lines = voucherLineMapper.selectCount(new LambdaQueryWrapper<GlVoucherLine>()
                .eq(GlVoucherLine::getSubjectId, subjectId));
        if (lines != null && lines > 0)
        {
            return true;
        }
        Long ledgers = ledgerMapper.selectCount(new LambdaQueryWrapper<GlLedger>()
                .eq(GlLedger::getSubjectId, subjectId));
        if (ledgers != null && ledgers > 0)
        {
            return true;
        }
        Long balances = balanceMapper.selectCount(new LambdaQueryWrapper<GlBalance>()
                .eq(GlBalance::getSubjectId, subjectId));
        return balances != null && balances > 0;
    }

    private void normalizeFlags(GlSubject subject)
    {
        subject.setCurrencyCheck(subject.getCurrencyCheck() == null ? 0 : subject.getCurrencyCheck());
        subject.setAuxiliaryCheck(subject.getAuxiliaryCheck() == null ? 0 : subject.getAuxiliaryCheck());
        subject.setCashFlowCheck(subject.getCashFlowCheck() == null ? 0 : subject.getCashFlowCheck());
    }
}
