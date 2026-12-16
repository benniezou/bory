package com.bory.qms.service.impl;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.qms.constant.QmsStatus;
import com.bory.qms.domain.QmQualityHold;
import com.bory.qms.domain.QmQualityTraceLink;
import com.bory.qms.Inspection.domain.InspectionTask;
import com.bory.qms.Inspection.mapper.InspectionTaskMapper;
import com.bory.qms.mapper.QmQualityHoldMapper;
import com.bory.qms.mapper.QmQualityTraceLinkMapper;
import com.bory.qms.noncon.domain.Nonconformance;
import com.bory.qms.noncon.mapper.NonconformanceMapper;
import com.bory.qms.service.IQualityTraceService;

/**
 * 质量追溯服务实现
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class QualityTraceServiceImpl implements IQualityTraceService
{
    private static final List<String> LINK_TYPES = List.of(
            "SOURCE", "CONSUME", "PRODUCE", "SHIP", "RETURN", "REWORK", "RELATED");

    @Autowired
    private QmQualityTraceLinkMapper traceLinkMapper;

    @Autowired
    private InspectionTaskMapper taskMapper;

    @Autowired
    private NonconformanceMapper ncrMapper;

    @Autowired
    private QmQualityHoldMapper holdMapper;

    @Override
    public Long addLink(QmQualityTraceLink link)
    {
        if (link == null)
        {
            throw new ServiceException("追溯关系参数为空");
        }
        if (!StringUtils.hasText(link.getLinkType()) || !LINK_TYPES.contains(link.getLinkType()))
        {
            throw new ServiceException("追溯关系类型非法：" + link.getLinkType());
        }
        if (!StringUtils.hasText(link.getFromBusinessType()) || link.getFromBusinessId() == null
                || !StringUtils.hasText(link.getToBusinessType()) || link.getToBusinessId() == null)
        {
            throw new ServiceException("追溯关系起止业务类型与ID必填");
        }
        QmQualityTraceLink existing = traceLinkMapper.selectOne(new LambdaQueryWrapper<QmQualityTraceLink>()
                .eq(QmQualityTraceLink::getLinkType, link.getLinkType())
                .eq(QmQualityTraceLink::getFromBusinessType, link.getFromBusinessType())
                .eq(QmQualityTraceLink::getFromBusinessId, link.getFromBusinessId())
                .eq(QmQualityTraceLink::getToBusinessType, link.getToBusinessType())
                .eq(QmQualityTraceLink::getToBusinessId, link.getToBusinessId())
                .eq(link.getBatchNo() != null, QmQualityTraceLink::getBatchNo, link.getBatchNo())
                .last("limit 1"));
        if (existing != null)
        {
            return existing.getId();
        }
        link.setId(null);
        link.setCreatedAt(new Date());
        traceLinkMapper.insert(link);
        return link.getId();
    }

    @Override
    public Map<String, Object> traceByBatch(String batchNo)
    {
        if (!StringUtils.hasText(batchNo))
        {
            throw new ServiceException("批次号必填");
        }
        List<QmQualityTraceLink> links = traceLinkMapper.selectList(new LambdaQueryWrapper<QmQualityTraceLink>()
                .eq(QmQualityTraceLink::getBatchNo, batchNo)
                .orderByAsc(QmQualityTraceLink::getId));
        List<InspectionTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<InspectionTask>()
                .eq(InspectionTask::getBatchNo, batchNo)
                .orderByDesc(InspectionTask::getCreatedAt));
        List<Nonconformance> ncrs = ncrMapper.selectList(new LambdaQueryWrapper<Nonconformance>()
                .eq(Nonconformance::getBatchNo, batchNo)
                .orderByDesc(Nonconformance::getReportedAt));
        List<QmQualityHold> holds = holdMapper.selectList(new LambdaQueryWrapper<QmQualityHold>()
                .eq(QmQualityHold::getBatchNo, batchNo)
                .orderByDesc(QmQualityHold::getHeldAt));
        Map<String, Object> result = new HashMap<>();
        result.put("batchNo", batchNo);
        result.put("links", links);
        result.put("tasks", tasks);
        result.put("ncrs", ncrs);
        result.put("holds", holds);
        return result;
    }

    @Override
    public Map<String, Object> traceByBusiness(String businessType, Long businessId)
    {
        if (!StringUtils.hasText(businessType) || businessId == null)
        {
            throw new ServiceException("业务类型与业务ID必填");
        }
        List<QmQualityTraceLink> links = traceLinkMapper.selectList(new LambdaQueryWrapper<QmQualityTraceLink>()
                .and(w -> w.eq(QmQualityTraceLink::getFromBusinessType, businessType)
                        .eq(QmQualityTraceLink::getFromBusinessId, businessId)
                        .or()
                        .eq(QmQualityTraceLink::getToBusinessType, businessType)
                        .eq(QmQualityTraceLink::getToBusinessId, businessId))
                .orderByAsc(QmQualityTraceLink::getId));
        Map<String, Object> result = new HashMap<>();
        result.put("businessType", businessType);
        result.put("businessId", businessId);
        result.put("links", links);
        if ("NONCONFORMANCE".equals(businessType))
        {
            Nonconformance ncr = ncrMapper.selectById(businessId);
            result.put("ncr", ncr);
            if (ncr != null)
            {
                result.put("holds", holdMapper.selectList(new LambdaQueryWrapper<QmQualityHold>()
                        .eq(QmQualityHold::getNcrId, businessId)));
            }
        }
        return result;
    }
}
