package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.DirectPurchaseLimitQuery;
import com.bory.gad.purchase.dto.DirectPurchaseLimitUpsertRequest;
import com.bory.gad.purchase.service.DirectPurchaseLimitService;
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
 * 零星采购限额配置接口（GAD-02.1.5 §4）。
 *
 * <p>限额是执行时三重校验（角色/分类/单笔金额）与拆单三式的数据源；
 * 启用/停用/金额调整均为 CAS 动作并要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/supply/direct-limit")
public class SupplyDirectLimitController extends BaseController {

    private final DirectPurchaseLimitService limitService;

    public SupplyDirectLimitController(DirectPurchaseLimitService limitService) {
        this.limitService = limitService;
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LIMIT_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DirectPurchaseLimitQuery query) {
        return getDataTable(limitService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LIMIT_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(limitService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LIMIT_ADD + "')")
    @Log(title = "零星采购限额新建", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DirectPurchaseLimitUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(limitService.create(request, idempotencyKey));
    }

    /** 金额/生效区间调整（乐观锁）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LIMIT_EDIT + "')")
    @Log(title = "零星采购限额调整", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DirectPurchaseLimitUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        limitService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LIMIT_ENABLE + "')")
    @Log(title = "零星采购限额启用", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/enable")
    public AjaxResult enable(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        limitService.enable(companyId, id, version, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LIMIT_ENABLE + "')")
    @Log(title = "零星采购限额停用", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/disable")
    public AjaxResult disable(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam("version") Integer version,
                              @RequestParam("reason") String reason,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        limitService.disable(companyId, id, version, reason, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LIMIT_EDIT + "')")
    @Log(title = "零星采购限额删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        limitService.remove(companyId, id, version, idempotencyKey);
        return AjaxResult.success();
    }
}
