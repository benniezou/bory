package com.bory.qms.sampling.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.sampling.domain.SamplingPlan;
import org.apache.ibatis.annotations.Mapper;

/**
 * 自定义抽样方案版本主表 Mapper，对应数据库表 qm_sampling_plan
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface SamplingPlanMapper extends BaseMapper<SamplingPlan>
{
}
