package com.bory.scm.supplier.risk.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.risk.domain.ScmSupplierSuspensionHistory;

public interface ScmSupplierSuspensionHistoryMapper extends BaseMapper<ScmSupplierSuspensionHistory>
{
    @Select("SELECT COALESCE(MAX(transition_no), 0) FROM scm_supplier_suspension_history "
            + "WHERE suspension_id = #{suspensionId}")
    Integer selectMaxTransitionNo(@Param("suspensionId") Long suspensionId);

    @Select("SELECT * FROM scm_supplier_suspension_history WHERE suspension_id = #{suspensionId} "
            + "ORDER BY transition_no ASC, id ASC")
    List<ScmSupplierSuspensionHistory> selectBySuspensionId(@Param("suspensionId") Long suspensionId);
}
