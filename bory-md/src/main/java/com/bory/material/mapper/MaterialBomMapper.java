package com.bory.material.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.material.domain.MaterialBom;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * BOM主表Mapper接口
 * <p>
 * 单表 CRUD 由 BaseMapper 生成。发布切换默认版本前必须先对成品物料加行级锁，
 * 保证同一物料的「归档旧版本 + 激活当前版本」严格串行；该锁必须落在 material 主表行上，
 * 因为 material_bom 允许多版本共存，锁 BOM 行挡不住另一个版本的并发发布。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface MaterialBomMapper extends BaseMapper<MaterialBom>
{
    /**
     * 对成品物料加行级排他锁
     *
     * @param materialId 成品物料ID
     * @return 物料ID，物料不存在时返回 null
     */
    @Select("SELECT id FROM material WHERE id = #{materialId} FOR UPDATE")
    Long lockParentMaterialForUpdate(@Param("materialId") Long materialId);
}
