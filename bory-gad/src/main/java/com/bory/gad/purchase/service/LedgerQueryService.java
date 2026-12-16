package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.LedgerQuery;
import com.bory.gad.purchase.vo.LedgerSummaryVO;
import com.bory.gad.purchase.vo.PurchaseLedgerVO;

/**
 * 采购台账查询（GAD-02.1.8 §5）。
 *
 * <p>台账是视图不是表：只有读接口，任何写台账的端点都不存在（裁决 1）。
 */
public interface LedgerQueryService {

    IPage<PurchaseLedgerVO> page(LedgerQuery query);

    /** 汇总：按币种分列，无跨币种合计。 */
    LedgerSummaryVO summary(LedgerQuery query);

    PurchaseLedgerVO detail(Long companyId, Long executionId);
}
