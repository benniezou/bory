package com.bory.material.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.material.domain.MaterialBom;
import org.apache.ibatis.annotations.Param;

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
    Long lockParentMaterialForUpdate(@Param("materialId") Long materialId);

    /**
     * 取号守卫（Q062 / BORY-12-0135）：查指定单号前缀下存量最大流水。
     * BOM 单号为前缀 + 纯数字流水（如 B7178，无 '-' 分隔），只统计流水段全数字的存量号；
     * 逻辑删除行不排除——删号不释放唯一键，口径同 Q048。
     *
     * @param prefix 单号前缀（如 B，流水段之前）
     * @return 该前缀下最大流水，无存量返回 null
     */
    Long selectMaxBomSerial(@Param("prefix") String prefix);
}
