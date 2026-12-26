package com.bory.fms.asset.service;

import java.util.List;
import java.util.Map;

import com.bory.fms.asset.domain.AssetCategory;
import com.bory.fms.asset.domain.dto.AssetCategoryMoveDTO;
import com.bory.fms.asset.domain.dto.AssetCategoryQuery;
import com.bory.fms.asset.domain.dto.AssetCategorySaveDTO;
import com.bory.fms.asset.domain.vo.AssetCategoryDetailVO;
import com.bory.fms.asset.domain.vo.AssetCategoryTreeVO;
import com.bory.fms.asset.domain.vo.AssetCategoryUsageVO;
import com.bory.fms.asset.domain.vo.AssetDepreciationPolicyVO;

/**
 * 固定资产分类字典 Service
 *
 * @author bory
 * @date 2026-12-04
 */
public interface IAssetCategoryService
{
    /** 查询资产分类树（管理端，包含停用节点） */
    List<AssetCategoryTreeVO> selectCategoryTree(AssetCategoryQuery query);

    /** 查询可选末级分类树（仅启用节点；非末级节点在树选择器中禁用） */
    List<AssetCategoryTreeVO> selectAvailableLeafTree();

    /** 查询分类详情（分类信息 + 引用数量 + 默认折旧规则） */
    AssetCategoryDetailVO selectCategoryDetail(Long id);

    /** 新增分类（返回雪花ID） */
    Long createCategory(AssetCategorySaveDTO dto);

    /** 修改分类（parentId 不允许在此变更，移动走 moveCategory） */
    void updateCategory(AssetCategorySaveDTO dto);

    /** 移动分类节点（重算层级与子树路径） */
    void moveCategory(AssetCategoryMoveDTO dto);

    /** 启用/停用分类 */
    void changeStatus(Long id, Integer status);

    /** 逻辑删除分类（有子分类或已被资产引用时拒绝） */
    void deleteCategory(Long id);

    /** 查询分类使用情况（引用数量 + 资产摘要） */
    AssetCategoryUsageVO selectUsage(Long id);

    /**
     * 资产建档使用：校验分类存在、启用且为末级，返回分类实体。
     * <p>不能只相信前端树选择结果，服务端必须二次校验。</p>
     */
    AssetCategory requireEnabledLeafCategory(Long categoryId);

    /**
     * 初始化固定资产分类模板（幂等）。
     * <p>按分类编码判断是否已存在；已存在的不覆盖管理员修改过的名称、状态与配置。</p>
     *
     * @return created/skipped/total 统计
     */
    Map<String, Object> seedDefaultCategories();

    /**
     * 导入国标细类分类字典（幂等）。
     * <p>数据源 classpath:asset-category/national-category.tsv，共 510 条 1~5 级；
     * 按分类编码判重，已存在的不覆盖；同时写入每条分类的默认折旧参数（年折旧率取税法口径）。</p>
     *
     * @return created/skipped/total/depreciationCreated/notDepreciated 统计
     */
    Map<String, Object> importNationalCategories();

    /** 查询固定资产折旧口径（税法口径参考表，仅展示） */
    AssetDepreciationPolicyVO selectDepreciationPolicy();
}
