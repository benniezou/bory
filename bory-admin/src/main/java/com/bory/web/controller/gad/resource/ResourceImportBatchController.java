package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.exchange.constants.ResourceImportBatchPermissions;
import com.bory.gad.resource.exchange.dto.ResourceImportBatchCreateRequest;
import com.bory.gad.resource.exchange.dto.ResourceImportBatchQuery;
import com.bory.gad.resource.exchange.dto.ResourceImportCancelRequest;
import com.bory.gad.resource.exchange.dto.ResourceImportLinesRequest;
import com.bory.gad.resource.exchange.service.IResourceImportBatchService;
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
 * 办公资源导入批次接口（GAD-03 批次4C2：gad_resource_import_batch / line）。
 *
 * <p>流程：UPLOADED 上传（维护明细）→ PRECHECK 预检（逐行标准化/校验/重复检测，无错误且有效行存在为 READY，否则 ERROR）
 * → CONFIRM 人工确认（READY 才允许，逐行创建正式资源档案、版本与状态历史，BATCH 形态同步初始化批次扩展）
 * → COMPLETED；UPLOADED/ERROR/READY/CONFIRMED 允许取消。
 */
@RestController
@RequestMapping("/gad/resource/import-batch")
public class ResourceImportBatchController extends BaseController {

    private final IResourceImportBatchService importBatchService;

    public ResourceImportBatchController(IResourceImportBatchService importBatchService) {
        this.importBatchService = importBatchService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceImportBatchPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceImportBatchQuery query) {
        return getDataTable(importBatchService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceImportBatchPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(importBatchService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceImportBatchPermissions.ADD + "')")
    @Log(title = "资源导入批次新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceImportBatchCreateRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(importBatchService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceImportBatchPermissions.LINE + "')")
    @Log(title = "资源导入明细维护", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/lines")
    public AjaxResult replaceLines(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestBody ResourceImportLinesRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        importBatchService.replaceLines(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceImportBatchPermissions.PRECHECK + "')")
    @Log(title = "资源导入预检", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/precheck")
    public AjaxResult precheck(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        importBatchService.precheck(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceImportBatchPermissions.CONFIRM + "')")
    @Log(title = "资源导入确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        importBatchService.confirm(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceImportBatchPermissions.CANCEL + "')")
    @Log(title = "资源导入取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceImportCancelRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        importBatchService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
