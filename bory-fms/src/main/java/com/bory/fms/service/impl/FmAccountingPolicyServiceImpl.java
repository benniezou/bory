package com.bory.fms.service.impl;

import java.util.List;
import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.StringUtils;
import com.bory.fms.domain.FmAccountingPolicy;
import com.bory.fms.mapper.FmAccountingPolicyMapper;
import com.bory.fms.service.IFmAccountingPolicyService;
import com.bory.fms.support.FmsAuditSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FmAccountingPolicyServiceImpl implements IFmAccountingPolicyService
{
    private final FmAccountingPolicyMapper policyMapper;

    public FmAccountingPolicyServiceImpl(FmAccountingPolicyMapper policyMapper)
    {
        this.policyMapper = policyMapper;
    }

    @Override
    public List<FmAccountingPolicy> selectEnabledList()
    {
        return policyMapper.selectList(new LambdaQueryWrapper<FmAccountingPolicy>()
                .eq(FmAccountingPolicy::getEnabled, 1)
                .orderByAsc(FmAccountingPolicy::getPolicyCode));
    }

    @Override
    public IPage<FmAccountingPolicy> selectPage(Page<FmAccountingPolicy> page, FmAccountingPolicy query)
    {
        LambdaQueryWrapper<FmAccountingPolicy> wrapper = new LambdaQueryWrapper<FmAccountingPolicy>()
                .like(StringUtils.isNotEmpty(query.getPolicyCode()), FmAccountingPolicy::getPolicyCode,
                        query.getPolicyCode())
                .like(StringUtils.isNotEmpty(query.getPolicyName()), FmAccountingPolicy::getPolicyName,
                        query.getPolicyName())
                .eq(query.getEnabled() != null, FmAccountingPolicy::getEnabled, query.getEnabled())
                .orderByAsc(FmAccountingPolicy::getPolicyCode)
                .orderByAsc(FmAccountingPolicy::getEffectiveDate);
        return policyMapper.selectPage(page, wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(FmAccountingPolicy policy)
    {
        validate(policy, null);
        policy.setId(null);
        policy.setIsDeleted(0);
        FmsAuditSupport.stampCreate(policy);
        policyMapper.insert(policy);
        return policy.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(FmAccountingPolicy policy)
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
        FmsAuditSupport.stampUpdate(policy);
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

    private void validate(FmAccountingPolicy policy, Long excludeId)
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
            JSON.parse(policy.getPolicyValue());
        }
        catch (Exception e)
        {
            throw new ServiceException("政策参数不是合法 JSON：" + e.getMessage());
        }
        if (policy.getEffectiveDate() == null)
        {
            throw new ServiceException("生效日期不能为空");
        }
        Long duplicated = policyMapper.selectCount(new LambdaQueryWrapper<FmAccountingPolicy>()
                .eq(FmAccountingPolicy::getPolicyCode, policy.getPolicyCode().trim())
                .eq(FmAccountingPolicy::getEffectiveDate, policy.getEffectiveDate())
                .ne(excludeId != null, FmAccountingPolicy::getId, excludeId));
        if (duplicated != null && duplicated > 0)
        {
            throw new ServiceException(String.format("政策编码【%s】在生效日期 %s 已存在",
                    policy.getPolicyCode(), policy.getEffectiveDate()));
        }
        policy.setPolicyCode(policy.getPolicyCode().trim());
    }
}
