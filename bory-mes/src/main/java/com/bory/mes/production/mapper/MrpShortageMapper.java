package com.bory.mes.production.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.production.domain.MrpShortage;
import org.apache.ibatis.annotations.Mapper;

/**
 * MRP 缺口快照 Mapper（按批次整批插入/删除，无自定义 SQL）。
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface MrpShortageMapper extends BaseMapper<MrpShortage>
{
}
