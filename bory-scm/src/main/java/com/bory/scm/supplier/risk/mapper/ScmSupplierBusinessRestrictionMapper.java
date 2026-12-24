package com.bory.scm.supplier.risk.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.risk.domain.ScmSupplierBusinessRestriction;

public interface ScmSupplierBusinessRestrictionMapper extends BaseMapper<ScmSupplierBusinessRestriction>
{
    @Select("SELECT * FROM scm_supplier_business_restriction WHERE id = #{id} FOR UPDATE")
    ScmSupplierBusinessRestriction selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM scm_supplier_business_restriction WHERE supplier_id = #{supplierId} "
            + "AND restriction_status = 'ACTIVE' ORDER BY id ASC")
    List<ScmSupplierBusinessRestriction> selectActiveBySupplierId(@Param("supplierId") Long supplierId);
}
