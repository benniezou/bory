package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.StockInboundQuery;
import com.bory.gad.purchase.dto.StockInboundUpsertRequest;
import com.bory.gad.purchase.service.StockInboundService;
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
 * 行政物品入库接口（GAD-02.1.7，矩阵 02.5.3.2.5）。
 *
 * <p>入库是「验收通过后量进入库存」的唯一入口：{@code confirm} 即过账，服务端在同一事务里
 * 完成主表 CAS、余额增量与库存流水，不在事务外暴露任何库存写接口。
 *
 * <p>提交与确认是两个端点、两个人（自审禁止由服务端按 {@code operator_id} 判定）。
 */
@RestController
@RequestMapping("/gad/supply/stock/inbound")
public class SupplyInboundController extends BaseController {

    private final StockInboundService inboundService;

    public SupplyInboundController(StockInboundService inboundService) {
        this.inboundService = inboundService;
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(StockInboundQuery query) {
        return getDataTable(inboundService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(inboundService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_QUERY + "')")
    @GetMapping("/{id}/actions")
    public AjaxResult actions(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(inboundService.availableActions(companyId, id));
    }

    /** 由验收单生成入库草稿（服务端二次校验验收单已复核通过）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_INBOUND + "')")
    @Log(title = "行政入库建单", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody StockInboundUpsertRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(inboundService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_INBOUND + "')")
    @Log(title = "行政入库提交复核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestParam("version") Integer version,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        inboundService.submit(companyId, id, version, idempotencyKey);
        return AjaxResult.success();
    }

    /** 确认过账（= 库存生效）：确认人不得是提交人。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_CONFIRM + "')")
    @Log(title = "行政入库确认过账", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestParam(value = "remark", required = false) String remark,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        inboundService.confirm(companyId, id, version, remark, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_CONFIRM + "')")
    @Log(title = "行政入库退回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestParam("version") Integer version,
                            @RequestParam("reason") String reason,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        inboundService.reject(companyId, id, version, reason, idempotencyKey);
        return AjaxResult.success();
    }

    /** 取消：仅未过账单据可整单取消（已生效走冲销，不属本切片）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_INBOUND + "')")
    @Log(title = "行政入库取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestParam("version") Integer version,
                            @RequestParam("reason") String reason,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        inboundService.cancel(companyId, id, version, reason, idempotencyKey);
        return AjaxResult.success();
    }
}
