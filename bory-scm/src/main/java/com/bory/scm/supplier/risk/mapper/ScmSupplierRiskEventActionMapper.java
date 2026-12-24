package com.bory.scm.supplier.risk.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskEventAction;

public interface ScmSupplierRiskEventActionMapper extends BaseMapper<ScmSupplierRiskEventAction>
{
    @Select("SELECT COALESCE(MAX(action_no), 0) FROM scm_supplier_risk_event_action "
            + "WHERE risk_event_id = #{riskEventId}")
    Integer selectMaxActionNo(@Param("riskEventId") Long riskEventId);

    @Select("SELECT * FROM scm_supplier_risk_event_action WHERE risk_event_id = #{riskEventId} "
            + "ORDER BY action_no ASC, id ASC")
    List<ScmSupplierRiskEventAction> selectByEventId(@Param("riskEventId") Long riskEventId);
}
