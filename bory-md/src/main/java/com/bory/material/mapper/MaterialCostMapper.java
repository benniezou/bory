package com.bory.material.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.material.domain.MaterialCost;
import org.apache.ibatis.annotations.Mapper;

/**
 * 物料成本 Mapper
 *
 * @author bory
 * @date 2026-12-12
 */
@Mapper
public interface MaterialCostMapper extends BaseMapper<MaterialCost>
{
}
