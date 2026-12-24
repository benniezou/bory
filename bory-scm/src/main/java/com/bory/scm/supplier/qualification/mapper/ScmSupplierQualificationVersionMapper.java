package com.bory.scm.supplier.qualification.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationVersion;

public interface ScmSupplierQualificationVersionMapper extends BaseMapper<ScmSupplierQualificationVersion>
{
    @Select("SELECT * FROM scm_supplier_qualification_version WHERE id = #{id} FOR UPDATE")
    ScmSupplierQualificationVersion selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM scm_supplier_qualification_version WHERE qualification_id = #{qualificationId} "
            + "ORDER BY version_no DESC, id DESC")
    List<ScmSupplierQualificationVersion> selectByQualificationId(@Param("qualificationId") Long qualificationId);

    @Select("SELECT MAX(version_no) FROM scm_supplier_qualification_version "
            + "WHERE qualification_id = #{qualificationId}")
    Integer selectMaxVersionNo(@Param("qualificationId") Long qualificationId);

    @Select("<script>SELECT COUNT(1) FROM scm_supplier_qualification_version "
            + "WHERE qualification_id = #{qualificationId} AND version_status = 'PENDING' "
            + "AND review_status IN ('DRAFT','SUBMITTED','UNDER_REVIEW','APPROVED')"
            + "<if test='excludeVersionId != null'> AND id &lt;&gt; #{excludeVersionId}</if>"
            + "</script>")
    int countInFlightByQualificationId(@Param("qualificationId") Long qualificationId,
            @Param("excludeVersionId") Long excludeVersionId);
}
