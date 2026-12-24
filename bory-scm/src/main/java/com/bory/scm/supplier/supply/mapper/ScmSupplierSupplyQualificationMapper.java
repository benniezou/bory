package com.bory.scm.supplier.supply.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualification;

public interface ScmSupplierSupplyQualificationMapper extends BaseMapper<ScmSupplierSupplyQualification>
{
    @Select("SELECT * FROM scm_supplier_supply_qualification WHERE id = #{id} FOR UPDATE")
    ScmSupplierSupplyQualification selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT COUNT(1) FROM scm_supplier_supply_qualification "
            + "WHERE supplier_material_id = #{supplierMaterialId} AND source_id = #{sourceId} "
            + "AND source_site_id = #{sourceSiteId} "
            + "AND qualification_status NOT IN ('REJECTED', 'WITHDRAWN', 'TERMINATED')")
    int countOpenByBusinessScope(@Param("supplierMaterialId") Long supplierMaterialId,
            @Param("sourceId") Long sourceId, @Param("sourceSiteId") Long sourceSiteId);

    @Select("<script>SELECT * FROM scm_supplier_supply_qualification "
            + "WHERE supplier_id = #{supplierId} AND material_id = #{materialId} "
            + "AND source_id = #{sourceId} AND source_site_id = #{sourceSiteId} "
            + "AND qualification_status = 'APPROVED' "
            + "<if test='excludeId != null'>AND id != #{excludeId} </if>"
            + "ORDER BY id ASC</script>")
    List<ScmSupplierSupplyQualification> selectActiveByScope(@Param("supplierId") Long supplierId,
            @Param("materialId") Long materialId, @Param("sourceId") Long sourceId,
            @Param("sourceSiteId") Long sourceSiteId, @Param("excludeId") Long excludeId);
}
