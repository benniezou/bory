package com.bory.qms.hold.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.hold.domain.QualityHoldEvent;
import org.apache.ibatis.annotations.Mapper;

/**
 * 质量冻结/释放审计事件 Mapper，对应数据库表 qm_quality_hold_event
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QualityHoldEventMapper extends BaseMapper<QualityHoldEvent>
{
}
