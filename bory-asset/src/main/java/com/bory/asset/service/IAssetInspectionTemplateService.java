package com.bory.asset.service;

import com.bory.asset.domain.dto.AssetInspectionTemplateBundleDTO;
import com.bory.asset.domain.AssetInspectionTemplate;
import com.bory.asset.domain.AssetInspectionTemplateItem;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;

/**
 * 点检模板 Service 接口
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IAssetInspectionTemplateService {
    List<AssetInspectionTemplate> listTemplates(AssetInspectionTemplate query);
    IPage<AssetInspectionTemplate> pageTemplates(Page<AssetInspectionTemplate> page, AssetInspectionTemplate query);
    AssetInspectionTemplateBundleDTO getTemplateBundle(Long templateId);
    List<AssetInspectionTemplateItem> listTemplateItems(Long templateId);
    Long createTemplate(AssetInspectionTemplateBundleDTO dto);
    boolean updateTemplate(AssetInspectionTemplateBundleDTO dto);
    boolean deleteTemplates(List<Long> ids);
}
