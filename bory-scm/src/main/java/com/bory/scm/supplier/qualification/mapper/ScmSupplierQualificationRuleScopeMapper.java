package com.bory.scm.supplier.qualification.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationRuleScope;

public interface ScmSupplierQualificationRuleScopeMapper extends BaseMapper<ScmSupplierQualificationRuleScope>
{
    @Select("SELECT * FROM scm_supplier_qualification_rule_scope WHERE rule_id = #{ruleId} "
            + "ORDER BY category_dimension, category_id, qualification_type_id, id")
    List<ScmSupplierQualificationRuleScope> selectByRuleId(@Param("ruleId") Long ruleId);
}
