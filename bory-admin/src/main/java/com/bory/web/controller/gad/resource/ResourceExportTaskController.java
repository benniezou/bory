package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.exchange.constants.ResourceExportTaskPermissions;
import com.bory.gad.resource.exchange.dto.ResourceExportCompleteRequest;
import com.bory.gad.resource.exchange.dto.ResourceExportFailRequest;
import com.bory.gad.resource.exchange.dto.ResourceExportTaskCreateRequest;
import com.bory.gad.resource.exchange.dto.ResourceExportTaskQuery;
import com.bory.gad.resource.exchange.service.IResourceExportTaskService;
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
 * 办公资源导出任务接口（GAD-03 批次4C2：gad_resource_export_task）。
 *
 * <p>流程：PENDING 申请（保存查询条件/字段/授权范围/脱敏配置快照）→ COMPLETED 完成（回写附件关系、导出记录数与下载有效期）
 * 或 FAILED 失败（必须说明原因）或 EXPIRED 过期（PENDING/PROCESSING/COMPLETED 允许过期）。
 */
@RestController
@RequestMapping("/gad/resource/export-task")
public class ResourceExportTaskController extends BaseController {

    private final IResourceExportTaskService exportTaskService;

    public ResourceExportTaskController(IResourceExportTaskService exportTaskService) {
        this.exportTaskService = exportTaskService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceExportTaskPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceExportTaskQuery query) {
        return getDataTable(exportTaskService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceExportTaskPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(exportTaskService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceExportTaskPermissions.ADD + "')")
    @Log(title = "资源导出任务申请", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceExportTaskCreateRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(exportTaskService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceExportTaskPermissions.COMPLETE + "')")
    @Log(title = "资源导出任务完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestBody ResourceExportCompleteRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        exportTaskService.complete(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceExportTaskPermissions.FAIL + "')")
    @Log(title = "资源导出任务失败", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/fail")
    public AjaxResult fail(@PathVariable("id") Long id,
                           @RequestParam(value = "companyId", required = false) Long companyId,
                           @RequestBody ResourceExportFailRequest request,
                           @RequestHeader(value = "Idempotency-Key", required = false)
                           String idempotencyKey) {
        exportTaskService.fail(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceExportTaskPermissions.EXPIRE + "')")
    @Log(title = "资源导出任务过期", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/expire")
    public AjaxResult expire(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        exportTaskService.expire(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }
}
