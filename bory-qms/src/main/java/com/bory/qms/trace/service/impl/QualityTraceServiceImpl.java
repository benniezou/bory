package com.bory.qms.trace.service.impl;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.qms.constant.QualityStatus;
import com.bory.qms.hold.domain.QualityHold;
import com.bory.qms.trace.domain.QualityTraceLink;
import com.bory.qms.inspection.domain.InspectionTask;
import com.bory.qms.inspection.mapper.InspectionTaskMapper;
import com.bory.qms.hold.mapper.QualityHoldMapper;
import com.bory.qms.trace.mapper.QualityTraceLinkMapper;
import com.bory.qms.noncon.domain.Nonconformance;
import com.bory.qms.noncon.mapper.NonconformanceMapper;
import com.bory.qms.trace.service.IQualityTraceService;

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
    private QualityTraceLinkMapper traceLinkMapper;

    @Autowired
    private InspectionTaskMapper taskMapper;

    @Autowired
    private NonconformanceMapper ncrMapper;

    @Autowired
    private QualityHoldMapper holdMapper;

    @Override
    public Long addLink(QualityTraceLink link)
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
        QualityTraceLink existing = traceLinkMapper.selectOne(new LambdaQueryWrapper<QualityTraceLink>()
                .eq(QualityTraceLink::getLinkType, link.getLinkType())
                .eq(QualityTraceLink::getFromBusinessType, link.getFromBusinessType())
                .eq(QualityTraceLink::getFromBusinessId, link.getFromBusinessId())
                .eq(QualityTraceLink::getToBusinessType, link.getToBusinessType())
                .eq(QualityTraceLink::getToBusinessId, link.getToBusinessId())
                .eq(link.getBatchNo() != null, QualityTraceLink::getBatchNo, link.getBatchNo())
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
        List<QualityTraceLink> links = traceLinkMapper.selectList(new LambdaQueryWrapper<QualityTraceLink>()
                .eq(QualityTraceLink::getBatchNo, batchNo)
                .orderByAsc(QualityTraceLink::getId));
        List<InspectionTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<InspectionTask>()
                .eq(InspectionTask::getBatchNo, batchNo)
                .orderByDesc(InspectionTask::getCreatedAt));
        List<Nonconformance> ncrs = ncrMapper.selectList(new LambdaQueryWrapper<Nonconformance>()
                .eq(Nonconformance::getBatchNo, batchNo)
                .orderByDesc(Nonconformance::getReportedAt));
        List<QualityHold> holds = holdMapper.selectList(new LambdaQueryWrapper<QualityHold>()
                .eq(QualityHold::getBatchNo, batchNo)
                .orderByDesc(QualityHold::getHeldAt));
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
        List<QualityTraceLink> links = traceLinkMapper.selectList(new LambdaQueryWrapper<QualityTraceLink>()
                .and(w -> w.eq(QualityTraceLink::getFromBusinessType, businessType)
                        .eq(QualityTraceLink::getFromBusinessId, businessId)
                        .or()
                        .eq(QualityTraceLink::getToBusinessType, businessType)
                        .eq(QualityTraceLink::getToBusinessId, businessId))
                .orderByAsc(QualityTraceLink::getId));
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
                result.put("holds", holdMapper.selectList(new LambdaQueryWrapper<QualityHold>()
                        .eq(QualityHold::getNcrId, businessId)));
            }
        }
        return result;
    }
}
