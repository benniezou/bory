package com.bory.scm.supplier.supply.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyScopeLock;

public interface ScmSupplierSupplyScopeLockMapper extends BaseMapper<ScmSupplierSupplyScopeLock>
{
    @Insert("INSERT IGNORE INTO scm_supplier_supply_scope_lock "
            + "(id, supplier_id, material_id, source_id, source_site_id, scope_key, "
            + "active_qualification_id, version, updated_at) "
            + "VALUES (#{id}, #{supplierId}, #{materialId}, #{sourceId}, #{sourceSiteId}, "
            + "#{scopeKey}, #{activeQualificationId}, #{version}, #{updatedAt})")
    int insertIgnore(ScmSupplierSupplyScopeLock lock);

    @Select("SELECT * FROM scm_supplier_supply_scope_lock "
            + "WHERE supplier_id = #{supplierId} AND material_id = #{materialId} "
            + "AND source_id = #{sourceId} AND source_site_id = #{sourceSiteId} FOR UPDATE")
    ScmSupplierSupplyScopeLock selectByScopeForUpdate(@Param("supplierId") Long supplierId,
            @Param("materialId") Long materialId, @Param("sourceId") Long sourceId,
            @Param("sourceSiteId") Long sourceSiteId);
}
