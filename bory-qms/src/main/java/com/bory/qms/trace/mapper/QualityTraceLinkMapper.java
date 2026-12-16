package com.bory.qms.trace.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.trace.domain.QualityTraceLink;
import org.apache.ibatis.annotations.Mapper;

/**
 * 质量跨业务批次追溯关系 Mapper，对应数据库表 qm_quality_trace_link
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QualityTraceLinkMapper extends BaseMapper<QualityTraceLink>
{
}
