package com.bory.scm.supplier.portal.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.portal.domain.ScmSupplierPortalIdentity;

public interface ScmSupplierPortalIdentityMapper extends BaseMapper<ScmSupplierPortalIdentity>
{
    @Select("SELECT * FROM scm_supplier_portal_identity WHERE portal_system = #{portalSystem} "
            + "AND external_user_id = #{externalUserId} LIMIT 1")
    ScmSupplierPortalIdentity selectByPortalUser(@Param("portalSystem") String portalSystem,
            @Param("externalUserId") String externalUserId);

    @Select("SELECT * FROM scm_supplier_portal_identity WHERE id = #{id} FOR UPDATE")
    ScmSupplierPortalIdentity selectByIdForUpdate(@Param("id") Long id);
}
