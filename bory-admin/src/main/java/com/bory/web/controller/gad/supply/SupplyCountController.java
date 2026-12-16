package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.StockCountEntryRequest;
import com.bory.gad.purchase.dto.StockCountQuery;
import com.bory.gad.purchase.dto.StockCountRecountRequest;
import com.bory.gad.purchase.dto.StockCountReleaseRequest;
import com.bory.gad.purchase.dto.StockCountUpsertRequest;
import com.bory.gad.purchase.service.StockCountService;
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
 * 库存盘点接口（GAD-02.2.5）。
 *
 * <p>状态机：DRAFT → RELEASED → COUNTING → SUBMITTED → APPROVED/REJECTED → POSTED；
 * 账面数与差异数受 count:view_book 权限控制，差异行须复盘后方可提交。
 */
@RestController
@RequestMapping("/gad/supply/stock/count")
public class SupplyCountController extends BaseController {

    private final StockCountService countService;

    public SupplyCountController(StockCountService countService) {
        this.countService = countService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.COUNT_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(StockCountQuery query) {
        return getDataTable(countService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.COUNT_VIEW + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(countService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.COUNT_VIEW + "')")
    @GetMapping("/{id}/actions")
    public AjaxResult actions(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(countService.availableActions(companyId, id));
    }

    // ------------------------------------------------------------ 单据维护

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.COUNT_ADD + "')")
    @Log(title = "行政盘点单新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody StockCountUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(countService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.COUNT_ADD + "')")
    @Log(title = "行政盘点单修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody StockCountUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        countService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    /** 释放盘点任务：按范围生成盘点明细并快照账面数。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.COUNT_ADD + "')")
    @Log(title = "行政盘点单释放", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/release")
    public AjaxResult release(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) StockCountReleaseRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        countService.release(companyId, id, request == null ? new StockCountReleaseRequest() : request,
                idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.COUNT_ADD + "')")
    @Log(title = "行政盘点单开始", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        countService.start(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.COUNT_ADD + "')")
    @Log(title = "行政盘点单删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        countService.remove(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 盘点作业

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.COUNT_ENTRY + "')")
    @Log(title = "行政盘点单录入", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/entry")
    public AjaxResult entry(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestBody StockCountEntryRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        countService.entry(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.COUNT_RECHECK + "')")
    @Log(title = "行政盘点单复盘", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/recount")
    public AjaxResult recount(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody StockCountRecountRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        countService.recount(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.COUNT_SUBMIT + "')")
    @Log(title = "行政盘点单提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        countService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.COUNT_REVIEW + "')")
    @Log(title = "行政盘点单审批", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/approve")
    public AjaxResult approve(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam(value = "comment", required = false) String comment,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        countService.approve(companyId, id, comment, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.COUNT_REVIEW + "')")
    @Log(title = "行政盘点单驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("reason") String reason,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        countService.reject(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }

    /** 盘点过账：按差异生成盘盈/盘亏流水并调整库存。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.COUNT_CONFIRM + "')")
    @Log(title = "行政盘点过账", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/post")
    public AjaxResult post(@PathVariable("id") Long id,
                           @RequestParam("companyId") Long companyId,
                           @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        countService.post(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.COUNT_CANCEL + "')")
    @Log(title = "行政盘点单取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("reason") String reason,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        countService.cancel(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }
}
