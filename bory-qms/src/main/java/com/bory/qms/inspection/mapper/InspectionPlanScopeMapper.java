package com.bory.qms.inspection.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.inspection.domain.InspectionPlanScope;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检验方案适用范围 Mapper，对应数据库表 qm_inspection_plan_scope
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface InspectionPlanScopeMapper extends BaseMapper<InspectionPlanScope>
{
}
