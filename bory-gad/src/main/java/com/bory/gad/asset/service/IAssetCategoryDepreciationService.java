package com.bory.gad.asset.service;

import com.bory.gad.asset.domain.AssetCategoryDepreciation;
import com.bory.gad.asset.domain.dto.AssetCategoryDepreciationSaveDTO;
import com.bory.gad.asset.domain.vo.AssetCategoryDepreciationVO;

/**
 * 固定资产分类默认折旧规则 Service
 *
 * @author bory
 * @date 2026-12-04
 */
public interface IAssetCategoryDepreciationService
{
    /** 查询分类默认折旧规则（未配置时返回 configured=false 的占位对象） */
    AssetCategoryDepreciationVO selectByCategoryId(Long categoryId);

    /** 资产建档使用：获取启用中的默认规则（未配置或已停用返回 null） */
    AssetCategoryDepreciation selectEnabledByCategoryId(Long categoryId);

    /** 保存分类默认折旧规则（仅末级分类） */
    void saveDefaultRule(AssetCategoryDepreciationSaveDTO dto);
}
