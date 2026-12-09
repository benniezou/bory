package com.bory.pmc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pmc.domain.PmcChangeOrder;
import org.apache.ibatis.annotations.Mapper;

/**
 * PMC 计划变更单头 Mapper
 * <p>
 * 头表读写全部走 BaseMapper + LambdaQueryWrapper（过滤列都是本表列，无 join 需求），
 * 行数统计的聚合 SQL 在 {@link PmcChangeLineMapper}（group by 的是行表）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcChangeOrderMapper extends BaseMapper<PmcChangeOrder>
{
}
