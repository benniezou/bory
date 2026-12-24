package com.bory.scm.supplier.admission.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRuleStep;

public interface ScmSupplierAdmissionRuleStepMapper extends BaseMapper<ScmSupplierAdmissionRuleStep>
{
    @Select("SELECT * FROM scm_supplier_admission_rule_step WHERE rule_id = #{ruleId} "
            + "ORDER BY step_no, id")
    List<ScmSupplierAdmissionRuleStep> selectByRuleId(@Param("ruleId") Long ruleId);
}
