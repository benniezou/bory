package com.bory.scm.supplier.risk.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskHardTriggerRule;

public interface ScmSupplierRiskHardTriggerRuleMapper extends BaseMapper<ScmSupplierRiskHardTriggerRule>
{
    @Select("SELECT * FROM scm_supplier_risk_hard_trigger_rule WHERE id = #{id} FOR UPDATE")
    ScmSupplierRiskHardTriggerRule selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT COALESCE(MAX(version_no), 0) FROM scm_supplier_risk_hard_trigger_rule "
            + "WHERE trigger_code = #{triggerCode}")
    Integer selectMaxVersionNo(@Param("triggerCode") String triggerCode);

    @Select("SELECT * FROM scm_supplier_risk_hard_trigger_rule WHERE trigger_code = #{triggerCode} "
            + "AND rule_status = 'ACTIVE' ORDER BY version_no DESC FOR UPDATE")
    List<ScmSupplierRiskHardTriggerRule> selectActiveByCodeForUpdate(@Param("triggerCode") String triggerCode);

    @Select("SELECT * FROM scm_supplier_risk_hard_trigger_rule WHERE rule_status = 'ACTIVE' "
            + "ORDER BY version_no DESC, id ASC")
    List<ScmSupplierRiskHardTriggerRule> selectActiveRules();
}
