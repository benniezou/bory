package com.bory.scm.supplier.risk.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskRuleItem;

public interface ScmSupplierRiskRuleItemMapper extends BaseMapper<ScmSupplierRiskRuleItem>
{
    @Select("SELECT * FROM scm_supplier_risk_rule_item WHERE rule_id = #{ruleId} ORDER BY sort_order ASC, id ASC")
    List<ScmSupplierRiskRuleItem> selectByRuleId(@Param("ruleId") Long ruleId);
}
