package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.InvoiceQuery;
import com.bory.gad.purchase.dto.InvoiceUpsertRequest;
import com.bory.gad.purchase.service.InvoiceService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 行政采购发票登记接口（GAD-02.1.8 §7 / D03 取 C）。
 *
 * <p>去重键 (供应商, 票号, 开票日期) 服务端强制：精确命中拒绝，同票号不同开票日标疑似重复交人工确认。
 * 写操作要求 Idempotency-Key 请求头，重复提交返回首次结果；作废为逻辑删除且仅限未结账期间的手工登记。
 */
@RestController
@RequestMapping("/gad/supply/invoice")
public class SupplyInvoiceController extends BaseController {

    private final InvoiceService invoiceService;

    public SupplyInvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(InvoiceQuery query) {
        return getDataTable(invoiceService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(invoiceService.detail(companyId, id));
    }

    // ------------------------------------------------------------ 登记 / 更正 / 作废

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_INVOICE + "')")
    @Log(title = "行政采购发票登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult register(@RequestBody InvoiceUpsertRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        return AjaxResult.success(invoiceService.register(request, idempotencyKey));
    }

    /** 更正：票号/开票日改动必须带更正说明，服务端留痕前后值。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_INVOICE + "')")
    @Log(title = "行政采购发票更正", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody InvoiceUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        invoiceService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_INVOICE + "')")
    @Log(title = "行政采购发票作废", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        invoiceService.remove(companyId, id, version, idempotencyKey);
        return AjaxResult.success();
    }
}
