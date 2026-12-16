package com.bory.qms.trace.service;

import java.util.Map;

import com.bory.qms.trace.domain.QualityTraceLink;

/**
 * 质量追溯服务（批次维度 + 业务对象维度，链接幂等）
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IQualityTraceService
{
    /** 新增追溯关系（同类型同起终点同批次幂等，返回已有记录ID） */
    Long addLink(QualityTraceLink link);

    Map<String, Object> traceByBatch(String batchNo);

    Map<String, Object> traceByBusiness(String businessType, Long businessId);
}
