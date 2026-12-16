package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.PurchaseTaskQuery;
import com.bory.gad.purchase.vo.PurchaseTaskVO;

import java.util.List;

/** 采购任务读侧（GAD-02.1.4）。 */
public interface PurchaseTaskQueryService {

    IPage<PurchaseTaskVO> page(PurchaseTaskQuery query);

    PurchaseTaskVO detail(Long companyId, Long id);

    /** 服务端动作矩阵（含数据范围）：前端只按它渲染按钮。 */
    List<String> availableActions(Long companyId, Long id);
}
