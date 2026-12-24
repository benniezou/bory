package com.bory.scm.supplier.improvement.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.improvement.domain.ScmSupplierImprovementAction;

public interface ScmSupplierImprovementActionMapper extends BaseMapper<ScmSupplierImprovementAction>
{
    @Select("SELECT * FROM scm_supplier_improvement_action WHERE id = #{id} FOR UPDATE")
    ScmSupplierImprovementAction selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT COALESCE(MAX(action_no), 0) FROM scm_supplier_improvement_action "
            + "WHERE plan_id = #{planId}")
    int selectMaxActionNo(@Param("planId") Long planId);

    @Select("SELECT * FROM scm_supplier_improvement_action WHERE plan_id = #{planId} "
            + "ORDER BY action_no ASC, id ASC")
    List<ScmSupplierImprovementAction> selectByPlanId(@Param("planId") Long planId);
}
