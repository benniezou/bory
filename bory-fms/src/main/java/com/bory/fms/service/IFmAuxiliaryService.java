package com.bory.fms.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.domain.FmAuxiliaryItem;
import com.bory.fms.domain.FmAuxiliaryType;

/** 辅助核算类型与项目服务 */
public interface IFmAuxiliaryService
{
    List<FmAuxiliaryType> selectTypes();

    FmAuxiliaryType requireType(Long id);

    Long createType(FmAuxiliaryType type);

    void updateType(FmAuxiliaryType type);

    void deleteType(Long id);

    IPage<FmAuxiliaryItem> selectItemPage(Page<FmAuxiliaryItem> page, Long typeId, String keyword);

    List<FmAuxiliaryItem> selectItemsByType(Long typeId);

    FmAuxiliaryItem requireItem(Long id);

    Long createItem(FmAuxiliaryItem item);

    void updateItem(FmAuxiliaryItem item);

    void deleteItem(Long id);
}
