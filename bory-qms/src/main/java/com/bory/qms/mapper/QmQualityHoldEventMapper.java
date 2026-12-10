package com.bory.qms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.domain.QmQualityHoldEvent;
import org.apache.ibatis.annotations.Mapper;

/**
 * 质量冻结/释放审计事件 Mapper，对应数据库表 qm_quality_hold_event
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QmQualityHoldEventMapper extends BaseMapper<QmQualityHoldEvent>
{
}
