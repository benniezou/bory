package com.bory.asset.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.asset.domain.AssetCategory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 资产分类字典 Mapper
 *
 * @author bory
 * @date 2026-12-04
 */
@Mapper
public interface AssetCategoryMapper extends BaseMapper<AssetCategory>
{
    /**
     * 分类编码唯一性预检：包含已逻辑删除行。
     * <p>唯一索引 uk_asset_category_code 不区分 del_flag，只查存活行会放行「复用已删编码」，
     * 到 insert 才抛 DuplicateKeyException。</p>
     */
    @Select("SELECT COUNT(*) FROM asset_category WHERE category_code = #{categoryCode}")
    long countByCodeIncludeDeleted(@Param("categoryCode") String categoryCode);

    /** 修改场景的编码唯一性预检：排除自身，包含已逻辑删除行 */
    @Select("SELECT COUNT(*) FROM asset_category WHERE category_code = #{categoryCode} AND id <> #{id}")
    long countByCodeIncludeDeletedExcludeId(@Param("categoryCode") String categoryCode, @Param("id") Long id);

    /** 按编码查询（包含已逻辑删除行），供初始化种子判断是否已存在 */
    @Select("SELECT * FROM asset_category WHERE category_code = #{categoryCode} LIMIT 1")
    AssetCategory selectByCodeIncludeDeleted(@Param("categoryCode") String categoryCode);

    /**
     * 自动编码取号：父节点下全部子编码（包含已逻辑删除行）。
     * <p>唯一索引 uk_asset_category_code 不区分 del_flag，不统计已删行会生成重复编码。</p>
     */
    @Select("SELECT category_code FROM asset_category WHERE parent_id = #{parentId}")
    List<String> selectChildCodesIncludeDeleted(@Param("parentId") Long parentId);

    /**
     * 初始化种子使用：一次取全部分类（包含已逻辑删除行）。
     * <p>del_flag 参与初始化判断，避免把已删除编码当成可用父级。</p>
     */
    @Select("SELECT * FROM asset_category")
    List<AssetCategory> selectAllIncludeDeleted();
}
