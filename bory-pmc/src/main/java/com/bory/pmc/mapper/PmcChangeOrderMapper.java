package com.bory.pmc.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pmc.domain.PmcChangeOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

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
    /**
     * 删除前清理同变更号的历史逻辑删除行，避免 uk_pmc_change_no 二次软删 1062。
     */
    int purgeDeletedChangeKeys(@Param("ids") List<Long> ids);
}
