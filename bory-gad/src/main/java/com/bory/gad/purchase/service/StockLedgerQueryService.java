package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.StockBalanceQuery;
import com.bory.gad.purchase.dto.StockTransactionQuery;
import com.bory.gad.purchase.vo.StockBalanceVO;
import com.bory.gad.purchase.vo.StockTransactionVO;

/**
 * 库存余额/流水只读查询（GAD-02.2.8）。
 *
 * <p>只读、无副作用；所有查询强制 company_id 谓词，数量一律字符串化输出，
 * 可用量口径 available = on_hand − reserved − frozen（02.1.7，库内列已保证）。
 */
public interface StockLedgerQueryService {

    IPage<StockBalanceVO> balancePage(StockBalanceQuery query);

    IPage<StockTransactionVO> transactionPage(StockTransactionQuery query);
}
