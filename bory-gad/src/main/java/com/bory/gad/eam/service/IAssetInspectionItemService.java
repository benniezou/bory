package com.bory.gad.eam.service;

import com.bory.gad.eam.domain.AssetInspectionItem;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;

/**
 * 点检项目 Service 接口
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IAssetInspectionItemService {
    List<AssetInspectionItem> listItems(AssetInspectionItem query);
    IPage<AssetInspectionItem> pageItems(Page<AssetInspectionItem> page, AssetInspectionItem query);
    AssetInspectionItem getItemById(Long id);
    Long createItem(AssetInspectionItem item);
    boolean updateItem(AssetInspectionItem item);
    boolean deleteItems(List<Long> ids);
}
