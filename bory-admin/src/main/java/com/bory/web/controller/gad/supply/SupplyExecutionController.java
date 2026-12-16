package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.PurchaseExecutionQuery;
import com.bory.gad.purchase.dto.PurchaseExecutionUpsertRequest;
import com.bory.gad.purchase.service.PurchaseExecutionCommandService;
import com.bory.gad.purchase.service.PurchaseExecutionQueryService;
import org.springframework.security.access.prepost.PreAuthorize;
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
 * 行政采购执行接口（GAD-02.1.5）。
 *
 * <p>确认动作同事务回写请购明细 purchased_qty 并重算任务完成度；
 * 红冲为独立负数执行单（原单转 REVERSED，不覆盖净额）。
 */
@RestController
@RequestMapping("/gad/supply/execution")
public class SupplyExecutionController extends BaseController {

    private final PurchaseExecutionQueryService queryService;

    private final PurchaseExecutionCommandService commandService;

    public SupplyExecutionController(PurchaseExecutionQueryService queryService,
                                     PurchaseExecutionCommandService commandService) {
        this.queryService = queryService;
        this.commandService = commandService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXECUTION_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(PurchaseExecutionQuery query) {
        return getDataTable(queryService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXECUTION_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXECUTION_QUERY + "')")
    @GetMapping("/{id}/actions")
    public AjaxResult actions(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.availableActions(companyId, id));
    }

    // ------------------------------------------------------------ 建档/编辑

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXECUTION_ADD + "')")
    @Log(title = "采购执行登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody PurchaseExecutionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(commandService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXECUTION_EDIT + "')")
    @Log(title = "采购执行修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody PurchaseExecutionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        commandService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 状态动作

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXECUTION_EDIT + "')")
    @Log(title = "采购执行提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.submit(companyId, id, version, idempotencyKey);
        return AjaxResult.success();
    }

    /** 确认执行：回写请购明细已购量 + 任务状态重算（同事务）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXECUTION_CONFIRM + "')")
    @Log(title = "采购执行确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam("version") Integer version,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.confirm(companyId, id, version, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXECUTION_CONFIRM + "')")
    @Log(title = "采购执行退回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/return")
    public AjaxResult returnBack(@PathVariable("id") Long id,
                                 @RequestParam("companyId") Long companyId,
                                 @RequestParam("version") Integer version,
                                 @RequestParam("reason") String reason,
                                 @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.returnBack(companyId, id, version, reason, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXECUTION_CANCEL + "')")
    @Log(title = "采购执行取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestParam("reason") String reason,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.cancel(companyId, id, version, reason, idempotencyKey);
        return AjaxResult.success();
    }

    /** 红冲：生成负数冲销执行单（已确认单唯一冲销通道）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXECUTION_REVERSE + "')")
    @Log(title = "采购执行红冲", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reverse")
    public AjaxResult reverse(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam("version") Integer version,
                              @RequestParam("reason") String reason,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(commandService.reverse(companyId, id, version, reason, idempotencyKey));
    }

    /** 回填采购订单号（ORDER 类型，po_sync_status → SYNCED）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXECUTION_EDIT + "')")
    @Log(title = "采购执行回填订单", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/link-order")
    public AjaxResult linkOrder(@PathVariable("id") Long id,
                                @RequestParam("companyId") Long companyId,
                                @RequestParam("version") Integer version,
                                @RequestParam("poRefNo") String poRefNo,
                                @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.linkOrder(companyId, id, version, poRefNo, idempotencyKey);
        return AjaxResult.success();
    }
}
