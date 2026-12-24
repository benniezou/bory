package com.bory.customer.service.impl;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.core.domain.entity.User;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.customer.domain.Customer;
import com.bory.customer.domain.CustomerOwner;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.mapper.CustomerOwnerMapper;
import com.bory.customer.service.ICustomerChangeLogService;
import com.bory.customer.service.ICustomerOwnerService;
import com.bory.customer.support.CustomerDataScopeSupport;
import com.bory.system.mapper.UserMapper;

/**
 * 客户负责人履历Service业务层处理
 *
 * @author bory
 * @date 2026-11-30
 */
@Service
public class CustomerOwnerServiceImpl extends ServiceImpl<CustomerOwnerMapper, CustomerOwner> implements ICustomerOwnerService
{
    private static final String FLAG_YES = "1";

    private static final String FLAG_NO = "0";

    private static final String POOL_PUBLIC = "0";

    private static final String POOL_PRIVATE = "1";

    private static final String MODULE_OWNER = "OWNER";

    @Autowired
    private CustomerOwnerMapper ownerMapper;

    @Autowired
    private CustomerMapper customerMapper;

    @Autowired
    private UserMapper sysUserMapper;

    @Autowired
    private ICustomerChangeLogService changeLogService;

    @Override
    public List<CustomerOwner> selectOwnerHistory(Long customerId)
    {
        if (customerId == null)
        {
            throw new ServiceException("客户ID不能为空");
        }
        if (CustomerDataScopeSupport.isRestricted())
        {
            Customer customer = customerMapper.selectById(customerId);
            if (customer != null)
            {
                CustomerDataScopeSupport.assertAccessible(customer);
            }
        }
        return ownerMapper.selectList(new LambdaQueryWrapper<CustomerOwner>()
                .eq(CustomerOwner::getCustomerId, customerId)
                .orderByDesc(CustomerOwner::getStartTime)
                .orderByDesc(CustomerOwner::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int assignOwner(Long customerId, Long ownerUserId, String poolStatus, String reason)
    {
        if (customerId == null)
        {
            throw new ServiceException("客户ID不能为空");
        }
        Customer customer = customerMapper.selectById(customerId);
        if (customer == null)
        {
            throw new ServiceException("客户不存在或已删除");
        }
        CustomerDataScopeSupport.assertAccessible(customer);
        Map<String, Object> before = ownerSnapshot(customer);
        String normalizedReason = StringUtils.substring(StringUtils.trimToNull(reason), 0, 255);

        String targetPool;
        if (ownerUserId == null)
        {
            targetPool = POOL_PUBLIC;
        }
        else
        {
            targetPool = StringUtils.isEmpty(poolStatus) ? POOL_PRIVATE : poolStatus;
            if (!POOL_PUBLIC.equals(targetPool) && !POOL_PRIVATE.equals(targetPool) && !"2".equals(targetPool))
            {
                throw new ServiceException("归属状态只能是0（公海池）、1（私海跟进中）或2（已成交）");
            }
            if (POOL_PUBLIC.equals(targetPool))
            {
                throw new ServiceException("有负责人的客户归属状态不能为公海池");
            }
        }

        User owner = null;
        if (ownerUserId != null)
        {
            owner = sysUserMapper.selectById(ownerUserId);
            if (owner == null)
            {
                throw new ServiceException("负责人不存在或已删除");
            }
            if (!"0".equals(owner.getStatus()))
            {
                throw new ServiceException("负责人账号已停用，不能接任客户");
            }
        }

        closeCurrent(customerId, normalizedReason);

        if (owner != null)
        {
            CustomerOwner history = new CustomerOwner();
            history.setCustomerId(customerId);
            history.setOwnerUserId(owner.getUserId());
            history.setOwnerUserName(StringUtils.isNotEmpty(owner.getCnName()) ? owner.getCnName() : owner.getUserName());
            history.setOwnerDeptName(null);
            history.setIsCurrent(FLAG_YES);
            history.setStartTime(new Date());
            history.setCreateBy(SecurityUtils.getUsername());
            try
            {
                ownerMapper.insert(history);
            }
            catch (DuplicateKeyException e)
            {
                throw new ServiceException("该客户已有在任负责人，请刷新后重试");
            }
        }

        try
        {
            customerMapper.update(null, new LambdaUpdateWrapper<Customer>()
                    .eq(Customer::getId, customerId)
                    .set(Customer::getOwnerUserId, ownerUserId)
                    .set(Customer::getPoolStatus, targetPool)
                    .set(Customer::getUpdateBy, SecurityUtils.getUsername())
                    .set(Customer::getGmtModified, new Date()));
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该客户已有在任负责人，请刷新后重试");
        }

        Customer after = customerMapper.selectById(customerId);
        changeLogService.record(customerId, customer.getCustomerCode(), MODULE_OWNER, "ASSIGN",
                before, ownerSnapshot(after), normalizedReason);
        return 1;
    }

    /** 关闭当前在任履历；无在任记录时为空操作 */
    private void closeCurrent(Long customerId, String reason)
    {
        ownerMapper.update(null, new LambdaUpdateWrapper<CustomerOwner>()
                .eq(CustomerOwner::getCustomerId, customerId)
                .eq(CustomerOwner::getIsCurrent, FLAG_YES)
                .set(CustomerOwner::getIsCurrent, FLAG_NO)
                .set(CustomerOwner::getEndTime, new Date())
                .set(CustomerOwner::getHandoverReason, reason)
                .set(CustomerOwner::getUpdateBy, SecurityUtils.getUsername())
                .set(CustomerOwner::getGmtModified, new Date()));
    }

    /** 日志快照：只记录归属变化的关键字段 */
    private Map<String, Object> ownerSnapshot(Customer customer)
    {
        if (customer == null)
        {
            return null;
        }
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("ownerUserId", customer.getOwnerUserId());
        item.put("poolStatus", customer.getPoolStatus());
        return item;
    }
}
