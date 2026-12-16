package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.service.FinanceSyncService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 财务数据同步接口（GAD-02.1.8 §8 / D04 取 C）。
 *
 * <p>只读历史 + 手动触发：同步仅在 GAD 内部追加 {@code gad_finance_sync_log} 留痕并汇总期间口径，
 * 不真正调用 FMS、不生成凭证、不改任何业务状态（AC8-E06 / PR-ACCNT-012）。
 * 付款/应付数据财务未回传时落 MISSING，台账付款列保持缺失（缺失≠0）。
 */
@RestController
@RequestMapping("/gad/supply/finance-sync")
public class SupplyFinanceSyncController extends BaseController {

    private final FinanceSyncService financeSyncService;

    public SupplyFinanceSyncController(FinanceSyncService financeSyncService) {
        this.financeSyncService = financeSyncService;
    }

    // ------------------------------------------------------------ 只读历史

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_QUERY + "')")
    @GetMapping("/history")
    public AjaxResult history(@RequestParam("companyId") Long companyId,
                              @RequestParam(value = "limit", required = false) Integer limit) {
        return AjaxResult.success(financeSyncService.history(companyId, limit));
    }

    /** 某期间某类型的最后一次同步结果：台账页提示数据新鲜度。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_QUERY + "')")
    @GetMapping("/latest")
    public AjaxResult latest(@RequestParam("companyId") Long companyId,
                             @RequestParam("syncType") String syncType,
                             @RequestParam(value = "periodKey", required = false) String periodKey) {
        return AjaxResult.success(financeSyncService.latest(companyId, syncType, periodKey));
    }

    // ------------------------------------------------------------ 手动同步

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_SYNC + "')")
    @Log(title = "行政采购财务同步", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult sync(@RequestParam("companyId") Long companyId,
                           @RequestParam("syncType") String syncType,
                           @RequestParam(value = "periodKey", required = false) String periodKey,
                           @RequestParam(value = "remark", required = false) String remark,
                           @RequestHeader(value = "Idempotency-Key", required = false)
                           String idempotencyKey) {
        return AjaxResult.success(financeSyncService.sync(companyId, syncType, periodKey,
                remark, idempotencyKey));
    }

    /** 单张发票推送财务（台账页动作）：只追加日志，同步失败不改变发票登记本身。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_SYNC + "')")
    @Log(title = "行政采购发票推送财务", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/invoice/{invoiceId}/sync")
    public AjaxResult syncInvoice(@PathVariable("invoiceId") Long invoiceId,
                                  @RequestParam("companyId") Long companyId,
                                  @RequestParam(value = "remark", required = false) String remark,
                                  @RequestHeader(value = "Idempotency-Key", required = false)
                                  String idempotencyKey) {
        return AjaxResult.success(financeSyncService.syncInvoice(companyId, invoiceId,
                remark, idempotencyKey));
    }
}
