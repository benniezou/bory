package com.bory.qms.hold.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.hold.domain.QualityHold;
import org.apache.ibatis.annotations.Mapper;

/**
 * 质量冻结控制记录 Mapper，对应数据库表 qm_quality_hold
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QualityHoldMapper extends BaseMapper<QualityHold>
{
}
