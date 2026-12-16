package com.bory.gad.purchase.service;

import com.bory.gad.purchase.vo.SupplyDashboardAmountVO;
import com.bory.gad.purchase.vo.SupplyDashboardTodoVO;

import java.util.List;

/**
 * 采购看板查询（02 采购看板，只读聚合）。
 */
public interface SupplyDashboardService {

    /** 待办计数：仅统计当前用户有权限的单据类型。 */
    SupplyDashboardTodoVO todos(Long companyId);

    /**
     * 期间四类金额，按币种分组。
     *
     * @param periodKey yyyyMM，可空表示不限期间
     */
    List<SupplyDashboardAmountVO> periodAmounts(Long companyId, String periodKey);
}
