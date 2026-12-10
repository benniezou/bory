package com.bory.pmc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pmc.domain.PmcKitCheckLine;
import org.apache.ibatis.annotations.Mapper;

/**
 * PMC 齐套检查明细 Mapper：明细行的分页/过滤都在 pmc_kit_check_line 单表内完成
 * （物料编码与名称建单时已快照到本表，模糊查询无需 join 主档）。
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcKitCheckLineMapper extends BaseMapper<PmcKitCheckLine>
{
}
