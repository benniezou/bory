package com.bory.gad.purchase.service;

import com.bory.gad.purchase.dto.ItemCategoryUpsertRequest;
import com.bory.gad.purchase.vo.ItemCategoryVO;

import java.util.List;

/** 行政物品分类树维护（GAD-02.1.1 §3，最多五级、物品只挂叶子）。 */
public interface ItemCategoryService {

    List<ItemCategoryVO> tree(Long companyId, String status);

    ItemCategoryVO detail(Long companyId, Long id);

    String create(ItemCategoryUpsertRequest request);

    void update(ItemCategoryUpsertRequest request);

    void changeStatus(Long companyId, Long id, String targetStatus, Integer version, String reason);

    void remove(Long companyId, Long id);
}
