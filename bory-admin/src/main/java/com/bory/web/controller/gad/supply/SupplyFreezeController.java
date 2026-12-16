package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.StockFreezeQuery;
import com.bory.gad.purchase.dto.StockFreezeUpsertRequest;
import com.bory.gad.purchase.service.StockFreezeService;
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
 * 库存冻结接口（GAD-02.2.6）。
 *
 * <p>冻结占用可用量；解冻须非冻结人复核，取消仅限冻结人本人。
 */
@RestController
@RequestMapping("/gad/supply/stock/freeze")
public class SupplyFreezeController extends BaseController {

    private final StockFreezeService freezeService;

    public SupplyFreezeController(StockFreezeService freezeService) {
        this.freezeService = freezeService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.FREEZE_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(StockFreezeQuery query) {
        return getDataTable(freezeService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.FREEZE_VIEW + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(freezeService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.FREEZE_VIEW + "')")
    @GetMapping("/{id}/actions")
    public AjaxResult actions(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(freezeService.availableActions(companyId, id));
    }

    // ------------------------------------------------------------ 状态动作

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.FREEZE_ADD + "')")
    @Log(title = "行政库存冻结", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody StockFreezeUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(freezeService.create(request, idempotencyKey));
    }

    /** 解冻：冻结人不能自行解冻，须他人复核。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.FREEZE_RELEASE + "')")
    @Log(title = "行政库存解冻", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/release")
    public AjaxResult release(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam("reason") String reason,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        freezeService.release(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.FREEZE_CANCEL + "')")
    @Log(title = "行政库存冻结取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("reason") String reason,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        freezeService.cancel(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }
}
