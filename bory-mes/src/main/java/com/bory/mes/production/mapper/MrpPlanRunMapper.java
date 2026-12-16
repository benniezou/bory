package com.bory.mes.production.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.production.domain.MrpPlanRun;
import org.apache.ibatis.annotations.Mapper;

/**
 * MRP 运算批次 Mapper
 * <p>
 * 批次只追加不修改状态以外的东西；状态收尾（SUCCESS/FAILED）由 MrpRunRecorder
 * 在独立事务里回写，故这里不需要自定义语句。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface MrpPlanRunMapper extends BaseMapper<MrpPlanRun>
{
}
