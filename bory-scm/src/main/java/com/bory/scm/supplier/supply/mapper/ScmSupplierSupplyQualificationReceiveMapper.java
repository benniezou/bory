package com.bory.scm.supplier.supply.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationReceive;

public interface ScmSupplierSupplyQualificationReceiveMapper
        extends BaseMapper<ScmSupplierSupplyQualificationReceive>
{
    @Select("SELECT * FROM scm_supplier_supply_qualification_receive "
            + "WHERE supply_qualification_id = #{qualificationId} ORDER BY receive_location_id ASC")
    List<ScmSupplierSupplyQualificationReceive> selectByQualificationId(
            @Param("qualificationId") Long qualificationId);

    @Select("SELECT * FROM scm_supplier_supply_qualification_receive "
            + "WHERE supply_qualification_id = #{qualificationId} AND is_current = 1 "
            + "ORDER BY receive_location_id ASC")
    List<ScmSupplierSupplyQualificationReceive> selectCurrentByQualificationId(
            @Param("qualificationId") Long qualificationId);
}
