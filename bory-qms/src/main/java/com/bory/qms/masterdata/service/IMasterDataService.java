package com.bory.qms.masterdata.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.qms.masterdata.domain.DefectCode;
import com.bory.qms.inspection.domain.InspectionItem;

/**
 * 质量基础数据服务（检验项目 / 缺陷代码）
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IMasterDataService
{
    IPage<InspectionItem> selectItemPage(Page<InspectionItem> page, InspectionItem query);

    List<InspectionItem> selectItemList();

    InspectionItem selectItem(Long id);

    void createItem(InspectionItem item, Long userId);

    void updateItem(InspectionItem item, Long userId);

    void deleteItem(Long id);

    IPage<DefectCode> selectDefectPage(Page<DefectCode> page, DefectCode query);

    List<DefectCode> selectDefectList();

    DefectCode selectDefect(Long id);

    void createDefect(DefectCode defect, Long userId);

    void updateDefect(DefectCode defect, Long userId);

    void deleteDefect(Long id);
}
