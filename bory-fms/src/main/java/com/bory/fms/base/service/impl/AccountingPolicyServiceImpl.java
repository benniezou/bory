package com.bory.fms.base.service.impl;

import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.StringUtils;
import com.bory.fms.base.domain.AccountingPolicy;
import com.bory.fms.base.mapper.AccountingPolicyMapper;
import com.bory.fms.base.service.IAccountingPolicyService;
import com.bory.fms.support.AuditSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.json.BoryJson;

@Service
public class AccountingPolicyServiceImpl implements IAccountingPolicyService
{
    private final AccountingPolicyMapper policyMapper;

    public AccountingPolicyServiceImpl(AccountingPolicyMapper policyMapper)
    {
        this.policyMapper = policyMapper;
    }

    @Override
    public List<AccountingPolicy> selectEnabledList()
    {
        return policyMapper.selectList(new LambdaQueryWrapper<AccountingPolicy>()
                .eq(AccountingPolicy::getEnabled, 1)
                .orderByAsc(AccountingPolicy::getPolicyCode));
    }

    @Override
    public IPage<AccountingPolicy> selectPage(Page<AccountingPolicy> page, AccountingPolicy query)
    {
        LambdaQueryWrapper<AccountingPolicy> wrapper = new LambdaQueryWrapper<AccountingPolicy>()
                .like(StringUtils.isNotEmpty(query.getPolicyCode()), AccountingPolicy::getPolicyCode,
                        query.getPolicyCode())
                .like(StringUtils.isNotEmpty(query.getPolicyName()), AccountingPolicy::getPolicyName,
                        query.getPolicyName())
                .eq(query.getEnabled() != null, AccountingPolicy::getEnabled, query.getEnabled())
                .orderByAsc(AccountingPolicy::getPolicyCode)
                .orderByAsc(AccountingPolicy::getEffectiveDate);
        return policyMapper.selectPage(page, wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(AccountingPolicy policy)
    {
        validate(policy, null);
        policy.setId(null);
        policy.setIsDeleted(0);
        AuditSupport.stampCreate(policy);
        policyMapper.insert(policy);
        return policy.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(AccountingPolicy policy)
    {
        if (policy == null || policy.getId() == null)
        {
            throw new ServiceException("核算政策主键不能为空");
        }
        OptimisticLockUtils.requireVersion(policy.getVersion(), "核算政策");
        if (policyMapper.selectById(policy.getId()) == null)
        {
            throw new ServiceException("核算政策不存在或已被删除");
        }
        validate(policy, policy.getId());
        AuditSupport.stampUpdate(policy);
        OptimisticLockUtils.checkUpdated(policyMapper.updateById(policy), "核算政策");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id)
    {
        if (id == null || policyMapper.selectById(id) == null)
        {
            return;
        }
        policyMapper.deleteById(id);
    }

    private void validate(AccountingPolicy policy, Long excludeId)
    {
        if (StringUtils.isEmpty(policy.getPolicyCode()))
        {
            throw new ServiceException("政策编码不能为空");
        }
        if (StringUtils.isEmpty(policy.getPolicyName()))
        {
            throw new ServiceException("政策名称不能为空");
        }
        if (StringUtils.isEmpty(policy.getPolicyValue()))
        {
            throw new ServiceException("政策参数不能为空，须为 JSON");
        }
        try
        {
            BoryJson.codec().readTree(policy.getPolicyValue());
        }
        catch (Exception e)
        {
            throw new ServiceException("政策参数不是合法 JSON：" + e.getMessage());
        }
        if (policy.getEffectiveDate() == null)
        {
            throw new ServiceException("生效日期不能为空");
        }
        Long duplicated = policyMapper.selectCount(new LambdaQueryWrapper<AccountingPolicy>()
                .eq(AccountingPolicy::getPolicyCode, policy.getPolicyCode().trim())
                .eq(AccountingPolicy::getEffectiveDate, policy.getEffectiveDate())
                .ne(excludeId != null, AccountingPolicy::getId, excludeId));
        if (duplicated != null && duplicated > 0)
        {
            throw new ServiceException(String.format("政策编码【%s】在生效日期 %s 已存在",
                    policy.getPolicyCode(), policy.getEffectiveDate()));
        }
        policy.setPolicyCode(policy.getPolicyCode().trim());
    }
}
