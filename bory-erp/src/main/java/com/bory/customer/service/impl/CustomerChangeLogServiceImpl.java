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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
    private static final Logger log = LoggerFactory.getLogger(CustomerChangeLogServiceImpl.class);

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
        CustomerChangeLog changeLog = new CustomerChangeLog();
        changeLog.setCustomerId(customerId);
        changeLog.setCustomerCode(StringUtils.isEmpty(customerCode) ? "" : customerCode);
        changeLog.setModuleType(moduleType);
        changeLog.setOperationType(operationType);
        changeLog.setBeforeSnapshot(toJson(before, customerId, moduleType, operationType, "beforeSnapshot"));
        changeLog.setAfterSnapshot(toJson(after, customerId, moduleType, operationType, "afterSnapshot"));
        changeLog.setChangeReason(StringUtils.substring(reason, 0, REASON_MAX_LENGTH));
        changeLog.setOperator(currentOperator(customerId));
        changeLog.setOperateTime(new Date());
        baseMapper.insert(changeLog);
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

    private String toJson(Object value, Long customerId, String moduleType, String operationType,
                          String snapshotName)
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
            log.warn("客户变更审计快照序列化失败，按字符串兜底：customerId={}, moduleType={}, operationType={}, snapshot={}",
                    customerId, moduleType, operationType, snapshotName, e);
            return String.valueOf(value);
        }
    }

    private String currentOperator(Long customerId)
    {
        try
        {
            return SecurityUtils.getUsername();
        }
        catch (Exception e)
        {
            log.warn("获取当前登录账号失败，客户变更审计操作人回退为 SYSTEM：customerId={}", customerId, e);
            return "SYSTEM";
        }
    }
}
