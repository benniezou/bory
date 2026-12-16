package com.bory.qms.sampling.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.sampling.domain.SamplingRule;
import org.apache.ibatis.annotations.Mapper;

/**
 * 自定义抽样规则明细（批量区间及Ac/Re） Mapper，对应数据库表 qm_sampling_rule
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface SamplingRuleMapper extends BaseMapper<SamplingRule>
{
}
