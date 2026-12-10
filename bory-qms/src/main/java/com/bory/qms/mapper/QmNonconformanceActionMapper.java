package com.bory.qms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.domain.QmNonconformanceAction;
import org.apache.ibatis.annotations.Mapper;

/**
 * 不合格处置执行记录 Mapper，对应数据库表 qm_nonconformance_action
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QmNonconformanceActionMapper extends BaseMapper<QmNonconformanceAction>
{
}
