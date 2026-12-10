package com.bory.qms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.domain.QmInspectionPlan;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检验方案版本主表 Mapper，对应数据库表 qm_inspection_plan
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QmInspectionPlanMapper extends BaseMapper<QmInspectionPlan>
{
}
