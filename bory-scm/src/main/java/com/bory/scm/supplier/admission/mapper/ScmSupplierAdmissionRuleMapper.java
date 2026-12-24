package com.bory.scm.supplier.admission.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRule;

public interface ScmSupplierAdmissionRuleMapper extends BaseMapper<ScmSupplierAdmissionRule>
{
    @Select("SELECT * FROM scm_supplier_admission_rule WHERE id = #{id} FOR UPDATE")
    ScmSupplierAdmissionRule selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT MAX(version_no) FROM scm_supplier_admission_rule WHERE rule_code = #{ruleCode}")
    Integer selectMaxVersionNoByRuleCode(@Param("ruleCode") String ruleCode);

    @Select("SELECT * FROM scm_supplier_admission_rule WHERE rule_status = 'ACTIVE' ORDER BY id")
    List<ScmSupplierAdmissionRule> selectActiveRules();

    @Update("UPDATE scm_supplier_admission_rule SET rule_status = 'INACTIVE' "
            + "WHERE rule_code = #{ruleCode} AND rule_status = 'ACTIVE' AND id <> #{excludeId}")
    int deactivateOtherActive(@Param("ruleCode") String ruleCode, @Param("excludeId") Long excludeId);
}
