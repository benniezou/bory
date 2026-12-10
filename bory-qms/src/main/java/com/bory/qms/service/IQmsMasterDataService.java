package com.bory.qms.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.qms.domain.QmDefectCode;
import com.bory.qms.domain.QmInspectionItem;

/**
 * 质量基础数据服务（检验项目 / 缺陷代码）
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IQmsMasterDataService
{
    IPage<QmInspectionItem> selectItemPage(Page<QmInspectionItem> page, QmInspectionItem query);

    List<QmInspectionItem> selectItemList();

    QmInspectionItem selectItem(Long id);

    void createItem(QmInspectionItem item, Long userId);

    void updateItem(QmInspectionItem item, Long userId);

    void deleteItem(Long id);

    IPage<QmDefectCode> selectDefectPage(Page<QmDefectCode> page, QmDefectCode query);

    List<QmDefectCode> selectDefectList();

    QmDefectCode selectDefect(Long id);

    void createDefect(QmDefectCode defect, Long userId);

    void updateDefect(QmDefectCode defect, Long userId);

    void deleteDefect(Long id);
}
