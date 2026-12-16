package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.StockReversalQuery;
import com.bory.gad.purchase.dto.StockReversalUpsertRequest;
import com.bory.gad.purchase.service.StockReversalService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 库存业务冲销接口（GAD-02.2.7）。
 *
 * <p>状态机：DRAFT → SUBMITTED → APPROVED/REJECTED → POSTED；过账反向落 REVERSAL 流水。
 */
@RestController
@RequestMapping("/gad/supply/stock/reversal")
public class SupplyReversalController extends BaseController {

    private final StockReversalService reversalService;

    public SupplyReversalController(StockReversalService reversalService) {
        this.reversalService = reversalService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REVERSAL_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(StockReversalQuery query) {
        return getDataTable(reversalService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REVERSAL_VIEW + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(reversalService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REVERSAL_VIEW + "')")
    @GetMapping("/{id}/actions")
    public AjaxResult actions(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(reversalService.availableActions(companyId, id));
    }

    // ------------------------------------------------------------ 单据维护

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REVERSAL_ADD + "')")
    @Log(title = "行政冲销单新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody StockReversalUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(reversalService.create(request, idempotencyKey));
    }

    // ------------------------------------------------------------ 状态动作

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REVERSAL_ADD + "')")
    @Log(title = "行政冲销单提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        reversalService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REVERSAL_REVIEW + "')")
    @Log(title = "行政冲销单审批", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/approve")
    public AjaxResult approve(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam(value = "comment", required = false) String comment,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        reversalService.approve(companyId, id, comment, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REVERSAL_REVIEW + "')")
    @Log(title = "行政冲销单驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("reason") String reason,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        reversalService.reject(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }

    /** 冲销过账：反向落 REVERSAL 流水并回补/扣减库存。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REVERSAL_POST + "')")
    @Log(title = "行政冲销过账", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/post")
    public AjaxResult post(@PathVariable("id") Long id,
                           @RequestParam("companyId") Long companyId,
                           @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        reversalService.post(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REVERSAL_CANCEL + "')")
    @Log(title = "行政冲销单取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("reason") String reason,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        reversalService.cancel(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }
}
