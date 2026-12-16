package com.bory.qms.noncon.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.noncon.domain.NonconformanceDisposition;
import org.apache.ibatis.annotations.Mapper;

/**
 * 不合格评审及处置决定 Mapper，对应数据库表 qm_nonconformance_disposition
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface NonconformanceDispositionMapper extends BaseMapper<NonconformanceDisposition>
{
}
