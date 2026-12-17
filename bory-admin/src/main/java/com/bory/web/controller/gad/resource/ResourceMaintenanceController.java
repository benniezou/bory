package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.usage.constants.ResourceMaintenancePermissions;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceActionRequest;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceFinishRequest;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceLinesRequest;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceQuery;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceUpsertRequest;
import com.bory.gad.resource.usage.service.IResourceMaintenanceService;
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
 * 办公资源维护接口（GAD-03 批次4D：gad_resource_maintenance / line）。
 *
 * <p>流程：DRAFT → PLANNED → PROCESSING（资源回写 MAINTENANCE）→ WAIT_ACCEPTANCE（必填维护结果）
 * → COMPLETED（验收人不得为制单人，资源 MAINTENANCE 回写 AVAILABLE）；DRAFT/PLANNED/PROCESSING 可取消；
 * 明细仅 DRAFT/PLANNED 允许整体替换。
 */
@RestController
@RequestMapping("/gad/resource/maintenance")
public class ResourceMaintenanceController extends BaseController {

    private final IResourceMaintenanceService maintenanceService;

    public ResourceMaintenanceController(IResourceMaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceMaintenancePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceMaintenanceQuery query) {
        return getDataTable(maintenanceService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceMaintenancePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(maintenanceService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceMaintenancePermissions.ADD + "')")
    @Log(title = "办公资源维护新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceMaintenanceUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(maintenanceService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceMaintenancePermissions.EDIT + "')")
    @Log(title = "办公资源维护修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ResourceMaintenanceUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        maintenanceService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceMaintenancePermissions.LINE + "')")
    @Log(title = "办公资源维护明细维护", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/lines")
    public AjaxResult replaceLines(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestBody(required = false) ResourceMaintenanceLinesRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        maintenanceService.replaceLines(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceMaintenancePermissions.PLAN + "')")
    @Log(title = "办公资源维护计划", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/plan")
    public AjaxResult plan(@PathVariable("id") Long id,
                           @RequestParam(value = "companyId", required = false) Long companyId,
                           @RequestHeader(value = "Idempotency-Key", required = false)
                           String idempotencyKey) {
        maintenanceService.plan(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceMaintenancePermissions.START + "')")
    @Log(title = "办公资源维护开始", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable("id") Long id,
                            @RequestParam(value = "companyId", required = false) Long companyId,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        maintenanceService.start(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceMaintenancePermissions.FINISH + "')")
    @Log(title = "办公资源维护完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/finish")
    public AjaxResult finish(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceMaintenanceFinishRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        maintenanceService.finish(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceMaintenancePermissions.ACCEPT + "')")
    @Log(title = "办公资源维护验收", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/accept")
    public AjaxResult accept(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        maintenanceService.accept(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceMaintenancePermissions.CANCEL + "')")
    @Log(title = "办公资源维护取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceMaintenanceActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        maintenanceService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
