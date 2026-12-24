package com.bory.scm.supplier.risk.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.risk.domain.ScmSupplierBusinessRestrictionHistory;

public interface ScmSupplierBusinessRestrictionHistoryMapper
        extends BaseMapper<ScmSupplierBusinessRestrictionHistory>
{
    @Select("SELECT COALESCE(MAX(transition_no), 0) FROM scm_supplier_business_restriction_history "
            + "WHERE restriction_id = #{restrictionId}")
    Integer selectMaxTransitionNo(@Param("restrictionId") Long restrictionId);

    @Select("SELECT * FROM scm_supplier_business_restriction_history WHERE restriction_id = #{restrictionId} "
            + "ORDER BY transition_no ASC, id ASC")
    List<ScmSupplierBusinessRestrictionHistory> selectByRestrictionId(@Param("restrictionId") Long restrictionId);
}
