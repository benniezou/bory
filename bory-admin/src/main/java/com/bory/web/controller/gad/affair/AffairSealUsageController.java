package com.bory.web.controller.gad.affair;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.affair.seal.constants.SealApplicationPermissions;
import com.bory.gad.affair.seal.dto.SealUsageQuery;
import com.bory.gad.affair.seal.dto.SealUsageRequest;
import com.bory.gad.affair.seal.service.ISealUsageService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 实际用印记录接口（ADM-09 V2.1）。
 *
 * <p>实际用印记录独立维护（PENDING/IN_PROGRESS/COMPLETED/CANCELLED），可追溯来源申请，
 * 动作不改变用印申请状态，也不产生任何审批记录。
 */
@RestController
@RequestMapping("/gad/affair/seal-usage")
public class AffairSealUsageController extends BaseController {

    private static final String READ_PERMS = SealApplicationPermissions.USAGE + ","
            + SealApplicationPermissions.QUERY + "," + SealApplicationPermissions.LIST;

    private final ISealUsageService sealUsageService;

    public AffairSealUsageController(ISealUsageService sealUsageService) {
        this.sealUsageService = sealUsageService;
    }

    @PreAuthorize("@ss.hasAnyPermi('" + READ_PERMS + "')")
    @GetMapping("/list")
    public TableDataInfo list(SealUsageQuery query) {
        return getDataTable(sealUsageService.page(query));
    }

    @PreAuthorize("@ss.hasAnyPermi('" + READ_PERMS + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id) {
        return AjaxResult.success(sealUsageService.detail(id));
    }

    @PreAuthorize("@ss.hasAnyPermi('" + READ_PERMS + "')")
    @GetMapping("/{id}/history")
    public AjaxResult history(@PathVariable("id") Long id) {
        return AjaxResult.success(sealUsageService.history(id));
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.USAGE + "')")
    @Log(title = "实际用印记录新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody SealUsageRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(sealUsageService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.USAGE + "')")
    @Log(title = "实际用印记录修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody SealUsageRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        sealUsageService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.USAGE + "')")
    @Log(title = "实际用印开始", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable("id") Long id,
                            @RequestBody(required = false) SealUsageRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        sealUsageService.start(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.USAGE + "')")
    @Log(title = "实际用印完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestBody(required = false) SealUsageRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        sealUsageService.complete(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.USAGE + "')")
    @Log(title = "实际用印取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestBody(required = false) SealUsageRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        sealUsageService.cancel(id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
