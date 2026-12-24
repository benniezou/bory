package com.bory.scm.supplier.supply.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * G08 跨模块只读引用校验（BORY 物料主档 / BORY 企业地点档案），只做存在与可用性查询，不写入。
 */
public interface ScmReferenceQueryMapper
{
    @Select("SELECT COUNT(1) FROM material WHERE id = #{materialId} "
            + "AND del_flag = '0' AND status = '0' AND audit_status = '1'")
    int countUsableMaterial(@Param("materialId") Long materialId);

    @Select("SELECT COUNT(1) FROM gad_site WHERE id = #{locationId} "
            + "AND del_flag = '0' AND status = 'ENABLED' AND is_selectable = 1")
    int countUsableReceiveLocation(@Param("locationId") Long locationId);
}
