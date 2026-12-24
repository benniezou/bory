package com.bory.customer.service.impl;

import java.util.Date;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.customer.domain.Customer;
import com.bory.customer.domain.CustomerChangeLog;
import com.bory.customer.mapper.CustomerChangeLogMapper;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.service.ICustomerChangeLogService;
import com.bory.customer.support.CustomerDataScopeSupport;
import com.bory.customer.support.CustomerMaskUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.type.TypeReference;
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

    @Autowired
    private CustomerMapper customerMapper;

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
        if (CustomerDataScopeSupport.isRestricted())
        {
            Customer customer = customerMapper.selectById(customerId);
            if (customer == null)
            {
                return List.of();
            }
            CustomerDataScopeSupport.assertAccessible(customer);
        }
        List<CustomerChangeLog> logs = baseMapper.selectList(new LambdaQueryWrapper<CustomerChangeLog>()
                .eq(CustomerChangeLog::getCustomerId, customerId)
                .eq(StringUtils.isNotEmpty(moduleType), CustomerChangeLog::getModuleType, moduleType)
                .orderByDesc(CustomerChangeLog::getOperateTime)
                .orderByDesc(CustomerChangeLog::getId)
                .last("LIMIT 500"));
        // 日志只增不改：历史快照里的手机号/邮箱/账号为明文，读取时统一脱敏
        logs.forEach(item -> {
            item.setBeforeSnapshot(maskSnapshotSensitive(item.getBeforeSnapshot()));
            item.setAfterSnapshot(maskSnapshotSensitive(item.getAfterSnapshot()));
        });
        return logs;
    }

    private String maskSnapshotSensitive(String snapshot)
    {
        if (StringUtils.isBlank(snapshot))
        {
            return snapshot;
        }
        try
        {
            Map<String, Object> parsed = objectMapper.readValue(snapshot, new TypeReference<Map<String, Object>>() {});
            if (!maskSensitiveFields(parsed))
            {
                return snapshot;
            }
            return objectMapper.writeValueAsString(parsed);
        }
        catch (Exception e)
        {
            log.warn("客户变更审计快照脱敏失败，按原文返回：snapshot={}", snapshot, e);
            return snapshot;
        }
    }

    /** 快照里出现过的敏感键：早期版本按原字段名落库，读取时按同族掩码规则补齐 */
    private static String maskByKey(String key, String value)
    {
        switch (key)
        {
            case "email":
                return CustomerMaskUtils.maskEmail(value);
            case "mobile":
            case "receiverMobile":
            case "phone":
            case "telephone":
                return CustomerMaskUtils.maskMobile(value);
            case "bankAccountNo":
            case "bankAccount":
                // maskBankAccount 只接受末四位；历史整串账号在此折叠成同样的展示格式
                return value.length() > 4 ? "**** **** **** " + value.substring(value.length() - 4) : value;
            default:
                return value;
        }
    }

    @SuppressWarnings("unchecked")
    private boolean maskSensitiveFields(Object value)
    {
        if (value instanceof Map<?, ?>)
        {
            Map<String, Object> map = (Map<String, Object>) value;
            boolean changed = false;
            for (Map.Entry<String, Object> entry : map.entrySet())
            {
                if (entry.getValue() instanceof String text)
                {
                    String masked = maskByKey(entry.getKey(), text);
                    if (!text.equals(masked))
                    {
                        entry.setValue(masked);
                        changed = true;
                    }
                }
                else if (maskSensitiveFields(entry.getValue()))
                {
                    changed = true;
                }
            }
            return changed;
        }
        if (value instanceof List<?> list)
        {
            boolean changed = false;
            for (Object element : list)
            {
                if (maskSensitiveFields(element))
                {
                    changed = true;
                }
            }
            return changed;
        }
        return false;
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
