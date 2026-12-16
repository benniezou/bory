package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.PurchaseExecutionQuery;
import com.bory.gad.purchase.vo.PurchaseExecutionVO;

import java.util.List;

/** 采购执行读侧（GAD-02.1.5）。 */
public interface PurchaseExecutionQueryService {

    IPage<PurchaseExecutionVO> page(PurchaseExecutionQuery query);

    PurchaseExecutionVO detail(Long companyId, Long id);

    List<String> availableActions(Long companyId, Long id);
}
