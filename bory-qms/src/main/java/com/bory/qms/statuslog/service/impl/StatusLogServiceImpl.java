package com.bory.qms.statuslog.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.qms.statuslog.domain.QmsStatusLog;
import com.bory.qms.statuslog.mapper.QmsStatusLogMapper;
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
    private QmsStatusLogMapper statusLogMapper;

    @Override
    public void log(String businessType, Long businessId, String fromStatus, String toStatus, String reason, Long operatorId)
    {
        QmsStatusLog log = new QmsStatusLog();
        log.setBusinessType(businessType);
        log.setBusinessId(businessId);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setChangeReason(reason);
        log.setOperatorId(operatorId == null ? 0L : operatorId);
        statusLogMapper.insert(log);
    }

    @Override
    public List<QmsStatusLog> listByBusiness(String businessType, Long businessId)
    {
        return statusLogMapper.selectList(new LambdaQueryWrapper<QmsStatusLog>()
                .eq(QmsStatusLog::getBusinessType, businessType)
                .eq(QmsStatusLog::getBusinessId, businessId)
                .orderByAsc(QmsStatusLog::getOperatedAt)
                .orderByAsc(QmsStatusLog::getId));
    }
}
