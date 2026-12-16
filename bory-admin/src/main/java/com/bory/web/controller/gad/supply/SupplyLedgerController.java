package com.bory.web.controller.gad.supply;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.page.TableDataInfo;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.LedgerQuery;
import com.bory.gad.purchase.service.LedgerQueryService;
import com.bory.gad.purchase.vo.LedgerSummaryVO;
import com.bory.gad.purchase.vo.PurchaseLedgerVO;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 采购账务台账只读接口（GAD-02.1.8 §5）。
 *
 * <p>台账是视图 `v_gad_purchase_ledger` 的投影，不提供任何写端点：金额行由
 * 「已确认 / 已冲销」的执行单产生，发票/付款/差异各自走自己的单据接口。
 * 汇总按币种分列，跨币种永不相加；companyId 必传并由服务层强制谓词。
 */
@RestController
@RequestMapping("/gad/supply/ledger")
public class SupplyLedgerController extends BaseController {

    private final LedgerQueryService ledgerQueryService;

    public SupplyLedgerController(LedgerQueryService ledgerQueryService) {
        this.ledgerQueryService = ledgerQueryService;
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(LedgerQuery query) {
        return getDataTable(ledgerQueryService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_LIST + "')")
    @GetMapping("/summary")
    public LedgerSummaryVO summary(LedgerQuery query) {
        return ledgerQueryService.summary(query);
    }

    /** 行详情按执行单号回溯（executionId 来自列表行，非台账自增键）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_QUERY + "')")
    @GetMapping("/{executionId}")
    public PurchaseLedgerVO detail(@RequestParam Long companyId, @PathVariable Long executionId) {
        return ledgerQueryService.detail(companyId, executionId);
    }
}
