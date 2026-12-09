package com.bory.qms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.domain.QmInspectionPlanScope;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检验方案适用范围 Mapper，对应数据库表 qm_inspection_plan_scope
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QmInspectionPlanScopeMapper extends BaseMapper<QmInspectionPlanScope>
{
}
