package com.bory.qms.inspection.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.inspection.domain.InspectionPlanItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检验方案项目及标准 Mapper，对应数据库表 qm_inspection_plan_item
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface InspectionPlanItemMapper extends BaseMapper<InspectionPlanItem>
{
}
