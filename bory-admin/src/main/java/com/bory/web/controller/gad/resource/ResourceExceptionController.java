package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.usage.constants.ResourceExceptionPermissions;
import com.bory.gad.resource.usage.dto.ResourceExceptionAssignRequest;
import com.bory.gad.resource.usage.dto.ResourceExceptionQuery;
import com.bory.gad.resource.usage.dto.ResourceExceptionResolveRequest;
import com.bory.gad.resource.usage.dto.ResourceExceptionUpsertRequest;
import com.bory.gad.resource.usage.service.IResourceExceptionService;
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
 * 办公资源异常记录接口（GAD-03 批次4D：gad_resource_exception）。
 *
 * <p>流程：OPEN → ASSIGNED（必填处理责任人）→ PROCESSING → RESOLVED（必填处理结果）
 * → CLOSED（复核人不得为解决人）；仅 OPEN/ASSIGNED 允许修改。
 */
@RestController
@RequestMapping("/gad/resource/exception")
public class ResourceExceptionController extends BaseController {

    private final IResourceExceptionService exceptionService;

    public ResourceExceptionController(IResourceExceptionService exceptionService) {
        this.exceptionService = exceptionService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceExceptionPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceExceptionQuery query) {
        return getDataTable(exceptionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceExceptionPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(exceptionService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceExceptionPermissions.ADD + "')")
    @Log(title = "办公资源异常新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceExceptionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(exceptionService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceExceptionPermissions.EDIT + "')")
    @Log(title = "办公资源异常修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ResourceExceptionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        exceptionService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceExceptionPermissions.ASSIGN + "')")
    @Log(title = "办公资源异常分配", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/assign")
    public AjaxResult assign(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceExceptionAssignRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        exceptionService.assign(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceExceptionPermissions.PROCESS + "')")
    @Log(title = "办公资源异常处理", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/process")
    public AjaxResult process(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        exceptionService.process(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceExceptionPermissions.RESOLVE + "')")
    @Log(title = "办公资源异常解决", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/resolve")
    public AjaxResult resolve(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) ResourceExceptionResolveRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        exceptionService.resolve(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceExceptionPermissions.VERIFY + "')")
    @Log(title = "办公资源异常复核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/verify")
    public AjaxResult verify(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        exceptionService.verify(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }
}
