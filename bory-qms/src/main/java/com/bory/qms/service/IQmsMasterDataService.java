package com.bory.qms.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.qms.domain.QmDefectCode;
import com.bory.qms.Inspection.domain.InspectionItem;

/**
 * 质量基础数据服务（检验项目 / 缺陷代码）
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IQmsMasterDataService
{
    IPage<InspectionItem> selectItemPage(Page<InspectionItem> page, InspectionItem query);

    List<InspectionItem> selectItemList();

    InspectionItem selectItem(Long id);

    void createItem(InspectionItem item, Long userId);

    void updateItem(InspectionItem item, Long userId);

    void deleteItem(Long id);

    IPage<QmDefectCode> selectDefectPage(Page<QmDefectCode> page, QmDefectCode query);

    List<QmDefectCode> selectDefectList();

    QmDefectCode selectDefect(Long id);

    void createDefect(QmDefectCode defect, Long userId);

    void updateDefect(QmDefectCode defect, Long userId);

    void deleteDefect(Long id);
}
