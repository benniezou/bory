package com.bory.qms.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.qms.domain.QmStatusLog;
import com.bory.qms.mapper.QmStatusLogMapper;
import com.bory.qms.service.IQmsStatusLogService;

/**
 * 质量业务状态审计服务实现
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class QmsStatusLogServiceImpl implements IQmsStatusLogService
{
    @Autowired
    private QmStatusLogMapper statusLogMapper;

    @Override
    public void log(String businessType, Long businessId, String fromStatus, String toStatus, String reason, Long operatorId)
    {
        QmStatusLog log = new QmStatusLog();
        log.setBusinessType(businessType);
        log.setBusinessId(businessId);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setChangeReason(reason);
        log.setOperatorId(operatorId == null ? 0L : operatorId);
        statusLogMapper.insert(log);
    }

    @Override
    public List<QmStatusLog> listByBusiness(String businessType, Long businessId)
    {
        return statusLogMapper.selectList(new LambdaQueryWrapper<QmStatusLog>()
                .eq(QmStatusLog::getBusinessType, businessType)
                .eq(QmStatusLog::getBusinessId, businessId)
                .orderByAsc(QmStatusLog::getOperatedAt)
                .orderByAsc(QmStatusLog::getId));
    }
}
