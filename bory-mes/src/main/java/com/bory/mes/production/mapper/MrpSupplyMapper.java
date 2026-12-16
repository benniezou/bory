package com.bory.mes.production.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.production.domain.MrpSupply;
import org.apache.ibatis.annotations.Mapper;

/**
 * MRP 供应快照 Mapper（按批次整批插入/删除，无自定义 SQL）。
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface MrpSupplyMapper extends BaseMapper<MrpSupply>
{
}
