package com.bory.scm.supplier.improvement.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.improvement.domain.ScmSupplierImprovementVerification;

public interface ScmSupplierImprovementVerificationMapper
        extends BaseMapper<ScmSupplierImprovementVerification>
{
    @Select("SELECT MAX(verification_round) FROM scm_supplier_improvement_verification "
            + "WHERE plan_id = #{planId} AND action_id = #{actionId}")
    Integer selectMaxRoundByAction(@Param("planId") Long planId, @Param("actionId") Long actionId);

    @Select("SELECT * FROM scm_supplier_improvement_verification WHERE plan_id = #{planId} "
            + "ORDER BY verification_round ASC, id ASC")
    List<ScmSupplierImprovementVerification> selectByPlanId(@Param("planId") Long planId);
}
