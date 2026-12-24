package com.bory.scm.supplier.admission.mapper;

import java.util.Collection;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmission;

public interface ScmSupplierAdmissionMapper extends BaseMapper<ScmSupplierAdmission>
{
    @Select("SELECT * FROM scm_supplier_admission WHERE id = #{id} FOR UPDATE")
    ScmSupplierAdmission selectByIdForUpdate(@Param("id") Long id);

    @Select("<script>SELECT COUNT(*) FROM scm_supplier_admission WHERE supplier_id = #{supplierId} "
            + "AND admission_status IN <foreach collection='statuses' item='status' open='(' separator=',' close=')'>"
            + "#{status}</foreach><if test='excludeId != null'> AND id &lt;&gt; #{excludeId}</if></script>")
    long countActiveBySupplierId(@Param("supplierId") Long supplierId,
            @Param("statuses") Collection<String> statuses, @Param("excludeId") Long excludeId);

    @Select("<script>SELECT COUNT(*) FROM scm_supplier_admission WHERE proposed_supplier_name = #{name} "
            + "AND admission_status IN ('DRAFT','SUBMITTED','UNDER_REVIEW','RETURNED') "
            + "<if test='excludeId != null'> AND id &lt;&gt; #{excludeId}</if></script>")
    long countActiveByProposedName(@Param("name") String name, @Param("excludeId") Long excludeId);
}
