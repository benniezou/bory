package com.bory.material.service;

import java.util.List;

import com.bory.material.domain.dto.MaterialCategoryAssignDTO;
import com.bory.material.domain.dto.MaterialCategoryNodeDTO;
import com.bory.material.domain.vo.MaterialCategoryTreeVO;
import com.bory.material.domain.vo.MaterialUncategorizedStatsVO;

/**
 * 物料分类层级与未分类治理 Service 接口（Q055 / BORY-12-0128）
 * <p>
 * 分类的存在性仍以字典 erp_material_category 为准，本服务只负责：
 * 层级树的读取与维护（upsert/移除）、分类完备度统计、未分类物料批量归类。
 * 具体业务分类清单属产品决策，系统不预置层级数据。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
public interface IMaterialCategoryService
{
    /**
     * 分类树（字典分类全集 + 层级 + 直接/汇总物料计数），未挂接层级的分类按一级节点返回
     */
    List<MaterialCategoryTreeVO> selectCategoryTree();

    /**
     * 分类完备度统计：未分类数量与占比、层级建设进度
     */
    MaterialUncategorizedStatsVO selectUncategorizedStats();

    /**
     * 维护某分类节点的层级（upsert：无行新建、有行视为移动/改排序）
     *
     * @return 节点ID
     */
    Long saveCategoryNode(MaterialCategoryNodeDTO dto);

    /**
     * 移除某分类的层级配置（回退为一级节点），存在子节点时禁止
     *
     * @return 影响行数
     */
    int removeCategoryNode(Long dictCode);

    /**
     * 批量归类：把一批物料挂到目标分类（目标必须是字典启用项，不允许指派回未分类）
     *
     * @return 归类成功的物料数
     */
    int assignMaterials(MaterialCategoryAssignDTO dto);
}
