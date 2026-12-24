package com.bory.scm.supplier.risk.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskRule;

public interface ScmSupplierRiskRuleMapper extends BaseMapper<ScmSupplierRiskRule>
{
    @Select("SELECT * FROM scm_supplier_risk_rule WHERE id = #{id} FOR UPDATE")
    ScmSupplierRiskRule selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT COALESCE(MAX(version_no), 0) FROM scm_supplier_risk_rule WHERE rule_code = #{ruleCode}")
    Integer selectMaxVersionNo(@Param("ruleCode") String ruleCode);

    @Select("SELECT * FROM scm_supplier_risk_rule WHERE rule_code = #{ruleCode} AND rule_status = 'ACTIVE' "
            + "ORDER BY version_no DESC FOR UPDATE")
    List<ScmSupplierRiskRule> selectActiveByCodeForUpdate(@Param("ruleCode") String ruleCode);

    @Select("SELECT * FROM scm_supplier_risk_rule WHERE assessment_scope = #{scope} "
            + "AND rule_status = 'ACTIVE' ORDER BY version_no DESC, id DESC")
    List<ScmSupplierRiskRule> selectActiveByScope(@Param("scope") String scope);
}
