package com.bory.mes.production.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.production.domain.ProdInspPlanHistory;
import org.apache.ibatis.annotations.Mapper;

/**
 * 生产巡检计划变更历史 Mapper
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface ProdInspPlanHistoryMapper extends BaseMapper<ProdInspPlanHistory>
{
}
