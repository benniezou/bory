package com.bory.scm.supplier.admission.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRuleScope;

public interface ScmSupplierAdmissionRuleScopeMapper extends BaseMapper<ScmSupplierAdmissionRuleScope>
{
    @Select("SELECT * FROM scm_supplier_admission_rule_scope WHERE rule_id = #{ruleId} "
            + "ORDER BY category_dimension, category_id, id")
    List<ScmSupplierAdmissionRuleScope> selectByRuleId(@Param("ruleId") Long ruleId);
}
