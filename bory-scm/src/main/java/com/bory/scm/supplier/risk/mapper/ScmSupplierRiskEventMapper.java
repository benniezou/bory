package com.bory.scm.supplier.risk.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskEvent;

public interface ScmSupplierRiskEventMapper extends BaseMapper<ScmSupplierRiskEvent>
{
    @Select("SELECT * FROM scm_supplier_risk_event WHERE id = #{id} FOR UPDATE")
    ScmSupplierRiskEvent selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM scm_supplier_risk_event WHERE source_system = #{sourceSystem} "
            + "AND source_event_id = #{sourceEventId} LIMIT 1")
    ScmSupplierRiskEvent selectBySource(@Param("sourceSystem") String sourceSystem,
            @Param("sourceEventId") String sourceEventId);
}
