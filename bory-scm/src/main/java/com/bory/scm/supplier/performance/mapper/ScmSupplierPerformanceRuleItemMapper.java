package com.bory.scm.supplier.performance.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceRuleItem;

public interface ScmSupplierPerformanceRuleItemMapper extends BaseMapper<ScmSupplierPerformanceRuleItem>
{
    @Select("SELECT * FROM scm_supplier_performance_rule_item WHERE rule_id = #{ruleId} ORDER BY sort_order ASC, id ASC")
    List<ScmSupplierPerformanceRuleItem> selectByRuleId(@Param("ruleId") Long ruleId);
}
