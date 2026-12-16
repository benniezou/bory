package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.StockTransferQuery;
import com.bory.gad.purchase.dto.StockTransferReceiveRequest;
import com.bory.gad.purchase.dto.StockTransferUpsertRequest;
import com.bory.gad.purchase.service.StockTransferService;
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
 * 库存调拨接口（GAD-02.2.4）。
 *
 * <p>状态机：DRAFT → SUBMITTED → APPROVED/REJECTED → IN_TRANSIT → COMPLETED；
 * 发运扣减调出仓、签收增加调入仓，状态动作各走各的端点。
 */
@RestController
@RequestMapping("/gad/supply/stock/transfer")
public class SupplyTransferController extends BaseController {

    private final StockTransferService transferService;

    public SupplyTransferController(StockTransferService transferService) {
        this.transferService = transferService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TRANSFER_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(StockTransferQuery query) {
        return getDataTable(transferService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TRANSFER_VIEW + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(transferService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TRANSFER_VIEW + "')")
    @GetMapping("/{id}/actions")
    public AjaxResult actions(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(transferService.availableActions(companyId, id));
    }

    // ------------------------------------------------------------ 单据维护

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TRANSFER_ADD + "')")
    @Log(title = "行政调拨单新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody StockTransferUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(transferService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TRANSFER_ADD + "')")
    @Log(title = "行政调拨单修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody StockTransferUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        transferService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 状态动作

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TRANSFER_ADD + "')")
    @Log(title = "行政调拨单提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        transferService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TRANSFER_REVIEW + "')")
    @Log(title = "行政调拨单审批", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/approve")
    public AjaxResult approve(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam(value = "comment", required = false) String comment,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        transferService.approve(companyId, id, comment, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TRANSFER_REVIEW + "')")
    @Log(title = "行政调拨单驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("reason") String reason,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        transferService.reject(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }

    /** 发运：调出仓扣减并落 TRANSFER_OUT 流水。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TRANSFER_SHIP + "')")
    @Log(title = "行政调拨单发运", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/ship")
    public AjaxResult ship(@PathVariable("id") Long id,
                           @RequestParam("companyId") Long companyId,
                           @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        transferService.ship(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    /** 签收：调入仓增加并落 TRANSFER_IN 流水，全部签收后单据完成。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TRANSFER_RECEIVE + "')")
    @Log(title = "行政调拨单签收", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/receive")
    public AjaxResult receive(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody StockTransferReceiveRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        transferService.receive(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TRANSFER_CANCEL + "')")
    @Log(title = "行政调拨单取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("reason") String reason,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        transferService.cancel(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TRANSFER_ADD + "')")
    @Log(title = "行政调拨单删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        transferService.remove(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }
}
