package com.bory.fms.base.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.base.domain.AuxiliaryItem;
import com.bory.fms.base.domain.AuxiliaryType;

/** 辅助核算类型与项目服务 */
public interface IAuxiliaryService
{
    List<AuxiliaryType> selectTypes();

    AuxiliaryType requireType(Long id);

    Long createType(AuxiliaryType type);

    void updateType(AuxiliaryType type);

    void deleteType(Long id);

    IPage<AuxiliaryItem> selectItemPage(Page<AuxiliaryItem> page, Long typeId, String keyword);

    List<AuxiliaryItem> selectItemsByType(Long typeId);

    AuxiliaryItem requireItem(Long id);

    Long createItem(AuxiliaryItem item);

    void updateItem(AuxiliaryItem item);

    void deleteItem(Long id);
}
