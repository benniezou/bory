package com.bory.web.controller.gad.supply;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.page.TableDataInfo;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.StockBalanceQuery;
import com.bory.gad.purchase.dto.StockTransactionQuery;
import com.bory.gad.purchase.service.StockLedgerQueryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 库存余额/流水只读接口（GAD-02.2.8 §3.2）。
 *
 * <p>纯查询、无写操作；company_id 必传并由服务层强制谓词，可用/现存/冻结/预留四量分列。
 */
@RestController
@RequestMapping("/gad/supply/stock")
public class SupplyStockLedgerController extends BaseController {

    private final StockLedgerQueryService ledgerQueryService;

    public SupplyStockLedgerController(StockLedgerQueryService ledgerQueryService) {
        this.ledgerQueryService = ledgerQueryService;
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_LIST + "')")
    @GetMapping("/balance/list")
    public TableDataInfo balanceList(StockBalanceQuery query) {
        return getDataTable(ledgerQueryService.balancePage(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_LIST + "')")
    @GetMapping("/transaction/list")
    public TableDataInfo transactionList(StockTransactionQuery query) {
        return getDataTable(ledgerQueryService.transactionPage(query));
    }
}
