package com.bory.scm.supplier.governance.mapper;

import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.governance.domain.ScmDataScopeRule;

public interface ScmDataScopeRuleMapper extends BaseMapper<ScmDataScopeRule>
{
    @Select("SELECT COALESCE(MAX(rule_version), 0) FROM scm_data_scope_rule WHERE rule_code = #{ruleCode}")
    Integer selectMaxVersionByCode(String ruleCode);
}
