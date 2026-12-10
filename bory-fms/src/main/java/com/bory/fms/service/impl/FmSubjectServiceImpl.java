package com.bory.fms.service.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.StringUtils;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmAuxiliaryType;
import com.bory.fms.domain.FmGlBalance;
import com.bory.fms.domain.FmGlLedger;
import com.bory.fms.domain.FmGlSubject;
import com.bory.fms.domain.FmGlSubjectAuxRule;
import com.bory.fms.domain.FmGlVoucherLine;
import com.bory.fms.domain.dto.SubjectAuxRuleSaveRequest;
import com.bory.fms.mapper.FmAuxiliaryTypeMapper;
import com.bory.fms.mapper.FmGlBalanceMapper;
import com.bory.fms.mapper.FmGlLedgerMapper;
import com.bory.fms.mapper.FmGlSubjectAuxRuleMapper;
import com.bory.fms.mapper.FmGlSubjectMapper;
import com.bory.fms.mapper.FmGlVoucherLineMapper;
import com.bory.fms.service.IFmSubjectService;
import com.bory.fms.support.FmsAuditSupport;
import com.bory.fms.support.SubjectTreeUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FmSubjectServiceImpl implements IFmSubjectService
{
    private final FmGlSubjectMapper subjectMapper;
    private final FmGlSubjectAuxRuleMapper auxRuleMapper;
    private final FmAuxiliaryTypeMapper auxiliaryTypeMapper;
    private final FmGlVoucherLineMapper voucherLineMapper;
    private final FmGlLedgerMapper ledgerMapper;
    private final FmGlBalanceMapper balanceMapper;

    public FmSubjectServiceImpl(FmGlSubjectMapper subjectMapper, FmGlSubjectAuxRuleMapper auxRuleMapper,
            FmAuxiliaryTypeMapper auxiliaryTypeMapper, FmGlVoucherLineMapper voucherLineMapper,
            FmGlLedgerMapper ledgerMapper, FmGlBalanceMapper balanceMapper)
    {
        this.subjectMapper = subjectMapper;
        this.auxRuleMapper = auxRuleMapper;
        this.auxiliaryTypeMapper = auxiliaryTypeMapper;
        this.voucherLineMapper = voucherLineMapper;
        this.ledgerMapper = ledgerMapper;
        this.balanceMapper = balanceMapper;
    }

    @Override
    public List<FmGlSubject> selectAll(boolean enabledOnly)
    {
        return subjectMapper.selectList(new LambdaQueryWrapper<FmGlSubject>()
                .eq(enabledOnly, FmGlSubject::getEnabled, 1)
                .orderByAsc(FmGlSubject::getSubjectCode));
    }

    @Override
    public List<FmGlSubject> selectTree(boolean enabledOnly)
    {
        return SubjectTreeUtils.buildTree(selectAll(enabledOnly));
    }

    @Override
    public FmGlSubject selectById(Long id)
    {
        FmGlSubject subject = id == null ? null : subjectMapper.selectById(id);
        if (subject == null)
        {
            throw new ServiceException("会计科目不存在或已被删除");
        }
        return subject;
    }

    @Override
    public FmGlSubject requireEnabledLeaf(Long id)
    {
        FmGlSubject subject = selectById(id);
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
    public Long create(FmGlSubject subject)
    {
        if (StringUtils.isEmpty(subject.getSubjectCode()))
        {
            throw new ServiceException("科目编码不能为空");
        }
        if (StringUtils.isEmpty(subject.getSubjectName()))
        {
            throw new ServiceException("科目名称不能为空");
        }
        if (!FmsConstants.SUBJECT_CATEGORIES.contains(subject.getSubjectCategory()))
        {
            throw new ServiceException("科目类别不合法");
        }
        if (!FmsConstants.DIRECTIONS.contains(subject.getBalanceDirection()))
        {
            throw new ServiceException("余额方向只能是 DEBIT 或 CREDIT");
        }
        FmGlSubject parent = null;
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
        FmsAuditSupport.stampCreate(subject);
        subjectMapper.insert(subject);
        if (parent != null && !Integer.valueOf(0).equals(parent.getIsLeaf()))
        {
            FmGlSubject update = new FmGlSubject();
            update.setId(parent.getId());
            update.setIsLeaf(0);
            update.setVersion(parent.getVersion());
            FmsAuditSupport.stampUpdate(update);
            subjectMapper.updateById(update);
        }
        return subject.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(FmGlSubject subject)
    {
        if (subject == null || subject.getId() == null)
        {
            throw new ServiceException("科目主键不能为空");
        }
        OptimisticLockUtils.requireVersion(subject.getVersion(), "会计科目");
        FmGlSubject existing = selectById(subject.getId());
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
            if (!FmsConstants.SUBJECT_CATEGORIES.contains(subject.getSubjectCategory())
                    || !FmsConstants.DIRECTIONS.contains(subject.getBalanceDirection()))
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
        FmsAuditSupport.stampUpdate(subject);
        OptimisticLockUtils.checkUpdated(subjectMapper.updateById(subject), "会计科目");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id)
    {
        FmGlSubject subject = selectById(id);
        Long children = subjectMapper.selectCount(new LambdaQueryWrapper<FmGlSubject>()
                .eq(FmGlSubject::getParentId, id));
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
        auxRuleMapper.delete(new LambdaQueryWrapper<FmGlSubjectAuxRule>()
                .eq(FmGlSubjectAuxRule::getSubjectId, id));
        subjectMapper.deleteById(id);
        if (subject.getParentId() != null)
        {
            Long siblings = subjectMapper.selectCount(new LambdaQueryWrapper<FmGlSubject>()
                    .eq(FmGlSubject::getParentId, subject.getParentId()));
            if (siblings != null && siblings == 0)
            {
                FmGlSubject parent = subjectMapper.selectById(subject.getParentId());
                if (parent != null)
                {
                    FmGlSubject update = new FmGlSubject();
                    update.setId(parent.getId());
                    update.setIsLeaf(1);
                    update.setVersion(parent.getVersion());
                    FmsAuditSupport.stampUpdate(update);
                    subjectMapper.updateById(update);
                }
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateEnabled(Long id, Integer enabled)
    {
        FmGlSubject subject = selectById(id);
        if (enabled == null || (enabled != 0 && enabled != 1))
        {
            throw new ServiceException("启用状态只能是 0 或 1");
        }
        FmGlSubject update = new FmGlSubject();
        update.setId(subject.getId());
        update.setEnabled(enabled);
        update.setVersion(subject.getVersion());
        FmsAuditSupport.stampUpdate(update);
        OptimisticLockUtils.checkUpdated(subjectMapper.updateById(update), "会计科目");
    }

    @Override
    public List<FmGlSubjectAuxRule> selectAuxRules(Long subjectId)
    {
        List<FmGlSubjectAuxRule> rules = auxRuleMapper.selectList(new LambdaQueryWrapper<FmGlSubjectAuxRule>()
                .eq(FmGlSubjectAuxRule::getSubjectId, subjectId)
                .orderByAsc(FmGlSubjectAuxRule::getId));
        List<FmAuxiliaryType> types = auxiliaryTypeMapper.selectList(null);
        List<FmAuxiliaryType> safeTypes = new ArrayList<>(types);
        for (FmGlSubjectAuxRule rule : rules)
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
        FmGlSubject subject = selectById(subjectId);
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
            FmAuxiliaryType type = auxiliaryTypeMapper.selectById(item.getAuxiliaryTypeId());
            if (type == null)
            {
                throw new ServiceException("辅助核算类型不存在或已被删除");
            }
            if (item.getRequiredFlag() != null && item.getRequiredFlag() != 0 && item.getRequiredFlag() != 1)
            {
                throw new ServiceException("必填标志只能是 0 或 1");
            }
        }
        auxRuleMapper.delete(new LambdaQueryWrapper<FmGlSubjectAuxRule>()
                .eq(FmGlSubjectAuxRule::getSubjectId, subjectId));
        for (SubjectAuxRuleSaveRequest.Item item : safeRules)
        {
            FmGlSubjectAuxRule rule = new FmGlSubjectAuxRule();
            rule.setSubjectId(subjectId);
            rule.setAuxiliaryTypeId(item.getAuxiliaryTypeId());
            rule.setRequiredFlag(item.getRequiredFlag() == null ? 0 : item.getRequiredFlag());
            rule.setIsDeleted(0);
            FmsAuditSupport.stampCreate(rule);
            auxRuleMapper.insert(rule);
        }
        FmGlSubject update = new FmGlSubject();
        update.setId(subject.getId());
        update.setAuxiliaryCheck(safeRules.isEmpty() ? 0 : 1);
        update.setVersion(subject.getVersion());
        FmsAuditSupport.stampUpdate(update);
        OptimisticLockUtils.checkUpdated(subjectMapper.updateById(update), "会计科目");
    }

    private void ensureCodeUnique(String subjectCode, Long excludeId)
    {
        Long duplicated = subjectMapper.selectCount(new LambdaQueryWrapper<FmGlSubject>()
                .eq(FmGlSubject::getSubjectCode, subjectCode)
                .ne(excludeId != null, FmGlSubject::getId, excludeId));
        if (duplicated != null && duplicated > 0)
        {
            throw new ServiceException(String.format("科目编码【%s】已存在", subjectCode));
        }
    }

    private boolean hasUsage(Long subjectId)
    {
        Long lines = voucherLineMapper.selectCount(new LambdaQueryWrapper<FmGlVoucherLine>()
                .eq(FmGlVoucherLine::getSubjectId, subjectId));
        if (lines != null && lines > 0)
        {
            return true;
        }
        Long ledgers = ledgerMapper.selectCount(new LambdaQueryWrapper<FmGlLedger>()
                .eq(FmGlLedger::getSubjectId, subjectId));
        if (ledgers != null && ledgers > 0)
        {
            return true;
        }
        Long balances = balanceMapper.selectCount(new LambdaQueryWrapper<FmGlBalance>()
                .eq(FmGlBalance::getSubjectId, subjectId));
        return balances != null && balances > 0;
    }

    private void normalizeFlags(FmGlSubject subject)
    {
        subject.setCurrencyCheck(subject.getCurrencyCheck() == null ? 0 : subject.getCurrencyCheck());
        subject.setAuxiliaryCheck(subject.getAuxiliaryCheck() == null ? 0 : subject.getAuxiliaryCheck());
        subject.setCashFlowCheck(subject.getCashFlowCheck() == null ? 0 : subject.getCashFlowCheck());
    }
}
