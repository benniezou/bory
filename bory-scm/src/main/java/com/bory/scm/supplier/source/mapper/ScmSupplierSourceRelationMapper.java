package com.bory.scm.supplier.source.mapper;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceRelation;

public interface ScmSupplierSourceRelationMapper extends BaseMapper<ScmSupplierSourceRelation>
{
    @Select("SELECT * FROM scm_supplier_source_rel WHERE id = #{id} FOR UPDATE")
    ScmSupplierSourceRelation selectByIdForUpdate(@Param("id") Long id);

    @Update("UPDATE scm_supplier_source_rel SET is_current = 0, expire_at = #{now} WHERE id = #{id} AND is_current = 1")
    int expireCurrentById(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Select("SELECT MAX(version_no) FROM scm_supplier_source_rel WHERE supplier_id = #{supplierId} "
            + "AND source_id = #{sourceId} AND relationship_type = #{relationshipType}")
    Integer selectMaxVersionNo(@Param("supplierId") Long supplierId, @Param("sourceId") Long sourceId,
            @Param("relationshipType") String relationshipType);
}
