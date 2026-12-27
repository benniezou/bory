package com.bory.sop.service;

import java.util.List;

import com.bory.sop.domain.SopCategory;

/**
 * SOP 分类目录服务（§3.1.1）：树 CRUD，同父同名防护。
 */
public interface ISopCategoryService
{
    List<SopCategory> list(SopCategory query);

    SopCategory getInfo(Long id);

    Long save(SopCategory category, Long operatorId);

    void update(SopCategory category, Long operatorId);

    void remove(Long id, Long operatorId);
}
