package com.bory.qms.statuslog.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.qms.statuslog.domain.StatusLog;
import com.bory.qms.statuslog.mapper.StatusLogMapper;
import com.bory.qms.statuslog.service.IStatusLogService;

/**
 * 质量业务状态审计服务实现
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class StatusLogServiceImpl implements IStatusLogService
{
    @Autowired
    private StatusLogMapper statusLogMapper;

    @Override
    public void log(String businessType, Long businessId, String fromStatus, String toStatus, String reason, Long operatorId)
    {
        StatusLog log = new StatusLog();
        log.setBusinessType(businessType);
        log.setBusinessId(businessId);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setChangeReason(reason);
        log.setOperatorId(operatorId == null ? 0L : operatorId);
        statusLogMapper.insert(log);
    }

    @Override
    public List<StatusLog> listByBusiness(String businessType, Long businessId)
    {
        return statusLogMapper.selectList(new LambdaQueryWrapper<StatusLog>()
                .eq(StatusLog::getBusinessType, businessType)
                .eq(StatusLog::getBusinessId, businessId)
                .orderByAsc(StatusLog::getOperatedAt)
                .orderByAsc(StatusLog::getId));
    }
}
