package com.bory.material.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.material.domain.MaterialCategory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 物料分类层级节点 Mapper（Q055 / BORY-12-0128）
 * <p>
 * 常规读写走 BaseMapper；节点移动后的子孙物化路径重算由 XML 一条 UPDATE 批量完成
 * （对齐地点档案 SiteMapper.updateDescendantPaths 惯例，路径段为 dict_code）。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@Mapper
public interface MaterialCategoryMapper extends BaseMapper<MaterialCategory>
{
    /**
     * 节点移动后批量重算子孙节点的物化路径与层级
     *
     * @param oldPrefix   被移动节点的旧物化路径
     * @param newPrefix   被移动节点的新物化路径
     * @param levelDelta  层级增量（新层级 - 旧层级）
     * @param excludeDictCode 被移动节点自身 dict_code（已由 updateById 单独更新，排除避免二次改写）
     * @return 更新行数
     */
    int updateDescendantPaths(@Param("oldPrefix") String oldPrefix,
                              @Param("newPrefix") String newPrefix,
                              @Param("levelDelta") int levelDelta,
                              @Param("excludeDictCode") Long excludeDictCode);
}
