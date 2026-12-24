package com.bory.scm.supplier.qualification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationRule;

public interface ScmSupplierQualificationRuleMapper extends BaseMapper<ScmSupplierQualificationRule>
{
    @Select("SELECT * FROM scm_supplier_qualification_rule WHERE id = #{id} FOR UPDATE")
    ScmSupplierQualificationRule selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT MAX(version_no) FROM scm_supplier_qualification_rule WHERE rule_code = #{ruleCode}")
    Integer selectMaxVersionNoByRuleCode(@Param("ruleCode") String ruleCode);

    @Update("UPDATE scm_supplier_qualification_rule SET rule_status = 'INACTIVE' "
            + "WHERE rule_code = #{ruleCode} AND rule_status = 'ACTIVE' AND id <> #{excludeId}")
    int deactivateOtherActive(@Param("ruleCode") String ruleCode, @Param("excludeId") Long excludeId);
}
