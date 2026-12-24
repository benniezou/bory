package com.bory.scm.supplier.master.mapper;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.bory.scm.supplier.master.domain.ScmSupplierContactTypeRel;

public interface ScmSupplierContactTypeRelMapper extends BaseMapper<ScmSupplierContactTypeRel>
{
    @Update("UPDATE scm_supplier_contact_type_rel SET is_current = 0, expire_at = #{now} "
            + "WHERE contact_id = #{contactId} AND is_current = 1")
    int expireCurrentByContact(@Param("contactId") Long contactId, @Param("now") LocalDateTime now);

    @Update("UPDATE scm_supplier_contact_type_rel SET is_current = 0, expire_at = #{now} "
            + "WHERE id = #{id} AND is_current = 1")
    int expireById(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Select("SELECT * FROM scm_supplier_contact_type_rel "
            + "WHERE supplier_id = #{supplierId} AND contact_type_id = #{contactTypeId} "
            + "AND contact_id <> #{contactId} AND is_current = 1 AND is_primary = 1 LIMIT 1 FOR UPDATE")
    ScmSupplierContactTypeRel selectConflictingPrimaryForUpdate(@Param("supplierId") Long supplierId,
            @Param("contactTypeId") Long contactTypeId, @Param("contactId") Long contactId);
}
