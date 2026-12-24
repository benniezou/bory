package com.bory.scm.supplier.portal.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.portal.domain.ScmSupplierPortalRequestLog;

public interface ScmSupplierPortalRequestLogMapper extends BaseMapper<ScmSupplierPortalRequestLog>
{
    @Select("SELECT * FROM scm_supplier_portal_request_log WHERE portal_system = #{portalSystem} "
            + "AND request_id = #{requestId} LIMIT 1")
    ScmSupplierPortalRequestLog selectByRequestId(@Param("portalSystem") String portalSystem,
            @Param("requestId") String requestId);

    @Select("SELECT * FROM scm_supplier_portal_request_log WHERE portal_system = #{portalSystem} "
            + "AND idempotency_key = #{idempotencyKey} LIMIT 1")
    ScmSupplierPortalRequestLog selectByIdempotencyKey(@Param("portalSystem") String portalSystem,
            @Param("idempotencyKey") String idempotencyKey);

    @Select("SELECT * FROM scm_supplier_portal_request_log WHERE id = #{id} FOR UPDATE")
    ScmSupplierPortalRequestLog selectByIdForUpdate(@Param("id") Long id);
}
