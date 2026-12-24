package com.bory.scm.supplier.performance.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceRule;

public interface ScmSupplierPerformanceRuleMapper extends BaseMapper<ScmSupplierPerformanceRule>
{
    @Select("SELECT * FROM scm_supplier_performance_rule WHERE id = #{id} FOR UPDATE")
    ScmSupplierPerformanceRule selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT COALESCE(MAX(version_no), 0) FROM scm_supplier_performance_rule WHERE rule_code = #{ruleCode}")
    int selectMaxVersionNo(@Param("ruleCode") String ruleCode);

    @Select("SELECT * FROM scm_supplier_performance_rule WHERE rule_code = #{ruleCode} AND rule_status = 'ACTIVE' FOR UPDATE")
    List<ScmSupplierPerformanceRule> selectActiveByCodeForUpdate(@Param("ruleCode") String ruleCode);
}
