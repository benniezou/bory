package com.bory.scm.supplier.governance.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.governance.domain.ScmDataScopeRuleItem;

public interface ScmDataScopeRuleItemMapper extends BaseMapper<ScmDataScopeRuleItem>
{
    @Select("SELECT * FROM scm_data_scope_rule_item WHERE rule_id = #{ruleId} ORDER BY priority ASC, id ASC")
    List<ScmDataScopeRuleItem> selectByRuleId(Long ruleId);
}
