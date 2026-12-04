package com.bory.customer.service.impl;

import java.util.Date;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.customer.domain.Customer;
import com.bory.customer.domain.CustomerChangeLog;
import com.bory.customer.mapper.CustomerChangeLogMapper;
import com.bory.customer.service.ICustomerChangeLogService;
import tools.jackson.databind.ObjectMapper;

/**
 * 客户变更审计日志Service业务层处理
 *
 * @author bory
 * @date 2026-11-30
 */
@Service
public class CustomerChangeLogServiceImpl extends ServiceImpl<CustomerChangeLogMapper, CustomerChangeLog>
        implements ICustomerChangeLogService
{
    /** 变更原因列长度上限 */
    private static final int REASON_MAX_LENGTH = 255;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public void record(Long customerId, String customerCode, String moduleType, String operationType,
                       Object before, Object after, String reason)
    {
        if (customerId == null)
        {
            return;
        }
        CustomerChangeLog log = new CustomerChangeLog();
        log.setCustomerId(customerId);
        log.setCustomerCode(StringUtils.isEmpty(customerCode) ? "" : customerCode);
        log.setModuleType(moduleType);
        log.setOperationType(operationType);
        log.setBeforeSnapshot(toJson(before));
        log.setAfterSnapshot(toJson(after));
        log.setChangeReason(StringUtils.substring(reason, 0, REASON_MAX_LENGTH));
        log.setOperator(currentOperator());
        log.setOperateTime(new Date());
        baseMapper.insert(log);
    }

    @Override
    public void record(Customer customer, String moduleType, String operationType,
                       Object before, Object after, String reason)
    {
        if (customer == null)
        {
            return;
        }
        record(customer.getId(), customer.getCustomerCode(), moduleType, operationType, before, after, reason);
    }

    @Override
    public List<CustomerChangeLog> selectLogs(Long customerId, String moduleType)
    {
        if (customerId == null)
        {
            return List.of();
        }
        return baseMapper.selectList(new LambdaQueryWrapper<CustomerChangeLog>()
                .eq(CustomerChangeLog::getCustomerId, customerId)
                .eq(StringUtils.isNotEmpty(moduleType), CustomerChangeLog::getModuleType, moduleType)
                .orderByDesc(CustomerChangeLog::getOperateTime)
                .orderByDesc(CustomerChangeLog::getId)
                .last("LIMIT 500"));
    }

    private String toJson(Object value)
    {
        if (value == null)
        {
            return null;
        }
        try
        {
            return objectMapper.writeValueAsString(value);
        }
        catch (Exception e)
        {
            return String.valueOf(value);
        }
    }

    private String currentOperator()
    {
        try
        {
            return SecurityUtils.getUsername();
        }
        catch (Exception e)
        {
            return "SYSTEM";
        }
    }
}
