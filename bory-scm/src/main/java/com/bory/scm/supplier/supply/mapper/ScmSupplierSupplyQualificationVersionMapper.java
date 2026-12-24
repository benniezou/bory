package com.bory.scm.supplier.supply.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationVersion;

public interface ScmSupplierSupplyQualificationVersionMapper
        extends BaseMapper<ScmSupplierSupplyQualificationVersion>
{
    @Select("SELECT * FROM scm_supplier_supply_qualification_version WHERE id = #{id} FOR UPDATE")
    ScmSupplierSupplyQualificationVersion selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM scm_supplier_supply_qualification_version "
            + "WHERE supply_qualification_id = #{qualificationId} ORDER BY version_no DESC, id DESC")
    List<ScmSupplierSupplyQualificationVersion> selectByQualificationId(
            @Param("qualificationId") Long qualificationId);

    @Select("SELECT MAX(version_no) FROM scm_supplier_supply_qualification_version "
            + "WHERE supply_qualification_id = #{qualificationId}")
    Integer selectMaxVersionNo(@Param("qualificationId") Long qualificationId);

    @Select("<script>SELECT COUNT(1) FROM scm_supplier_supply_qualification_version "
            + "WHERE supply_qualification_id = #{qualificationId} AND version_status = 'PENDING' "
            + "AND review_status IN ('DRAFT', 'SUBMITTED', 'UNDER_REVIEW', 'APPROVED') "
            + "<if test='excludeVersionId != null'>AND id != #{excludeVersionId} </if>"
            + "</script>")
    int countInFlightByQualificationId(@Param("qualificationId") Long qualificationId,
            @Param("excludeVersionId") Long excludeVersionId);
}
