package com.bory.scm.supplier.supply.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyShipping;

public interface ScmSupplierSupplyShippingMapper extends BaseMapper<ScmSupplierSupplyShipping>
{
    @Select("SELECT * FROM scm_supplier_supply_shipping "
            + "WHERE supply_qualification_id = #{qualificationId} ORDER BY supplier_site_id ASC")
    List<ScmSupplierSupplyShipping> selectByQualificationId(@Param("qualificationId") Long qualificationId);

    @Select("SELECT * FROM scm_supplier_supply_shipping "
            + "WHERE supply_qualification_id = #{qualificationId} AND shipping_status = 'ACTIVE' "
            + "ORDER BY supplier_site_id ASC")
    List<ScmSupplierSupplyShipping> selectActiveByQualificationId(
            @Param("qualificationId") Long qualificationId);
}
