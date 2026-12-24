package com.bory.qms.noncon.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.noncon.domain.Nonconformance;
import org.apache.ibatis.annotations.Mapper;

/**
 * 不合格品报告/NCR Mapper，对应数据库表 qm_nonconformance
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface NonconformanceMapper extends BaseMapper<Nonconformance>
{
}
