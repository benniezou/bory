package com.bory.scm.supplier.delivery.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsn;

public interface ScmSupplierAsnMapper extends BaseMapper<ScmSupplierAsn>
{
    @Select("SELECT * FROM scm_supplier_asn WHERE id = #{id} FOR UPDATE")
    ScmSupplierAsn selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM scm_supplier_asn WHERE source_system = #{sourceSystem} "
            + "AND source_request_id = #{sourceRequestId} LIMIT 1")
    ScmSupplierAsn selectBySourceRequest(@Param("sourceSystem") String sourceSystem,
            @Param("sourceRequestId") String sourceRequestId);

    @Select("SELECT * FROM scm_supplier_asn WHERE source_system = #{sourceSystem} "
            + "AND source_asn_id = #{sourceAsnId} LIMIT 1")
    ScmSupplierAsn selectBySourceAsn(@Param("sourceSystem") String sourceSystem,
            @Param("sourceAsnId") String sourceAsnId);
}
