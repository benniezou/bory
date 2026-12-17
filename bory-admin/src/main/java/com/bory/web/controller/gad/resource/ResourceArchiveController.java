package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.archive.constants.ResourceArchivePermissions;
import com.bory.gad.resource.archive.dto.ResourceArchiveQuery;
import com.bory.gad.resource.archive.dto.ResourceArchiveUpsertRequest;
import com.bory.gad.resource.archive.dto.ResourceLocationChangeRequest;
import com.bory.gad.resource.archive.dto.ResourceOwnershipChangeRequest;
import com.bory.gad.resource.archive.dto.ResourceStatusChangeRequest;
import com.bory.gad.resource.archive.service.IResourceArchiveService;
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
 * 办公资源档案接口（GAD-03 批次4B：主档 + 属性值 + 版本/状态/来源/地点/归属历史）。
 *
 * <p>建档仅生成 DRAFT 草稿且不占用编码；建档确认时发放永久编码（GAD-RS-xxxxxx）并写 CREATE 版本。
 * 修改仅限草稿；状态/地点/归属变更均推进版本号，历史只追加；所有写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/resource/archive")
public class ResourceArchiveController extends BaseController {

    private final IResourceArchiveService archiveService;

    public ResourceArchiveController(IResourceArchiveService archiveService) {
        this.archiveService = archiveService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceArchivePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceArchiveQuery query) {
        return getDataTable(archiveService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceArchivePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(archiveService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceArchivePermissions.ADD + "')")
    @Log(title = "资源档案新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceArchiveUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(archiveService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceArchivePermissions.EDIT + "')")
    @Log(title = "资源档案修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ResourceArchiveUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        archiveService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceArchivePermissions.CONFIRM + "')")
    @Log(title = "资源建档确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        archiveService.confirm(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceArchivePermissions.STATUS + "')")
    @Log(title = "资源档案状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestBody(required = false) ResourceStatusChangeRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        archiveService.changeStatus(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceArchivePermissions.VERSION + "')")
    @GetMapping("/{id}/versions")
    public AjaxResult versions(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(archiveService.versions(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceArchivePermissions.VERSION + "')")
    @GetMapping("/{id}/status-history")
    public AjaxResult statusHistory(@PathVariable("id") Long id,
                                    @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(archiveService.statusHistory(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceArchivePermissions.SOURCE + "')")
    @GetMapping("/{id}/sources")
    public AjaxResult sources(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(archiveService.sources(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceArchivePermissions.LOCATION + "')")
    @GetMapping("/{id}/location-history")
    public AjaxResult locationHistory(@PathVariable("id") Long id,
                                      @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(archiveService.locationHistory(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceArchivePermissions.LOCATION + "')")
    @Log(title = "资源地点变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/location")
    public AjaxResult changeLocation(@PathVariable("id") Long id,
                                     @RequestParam(value = "companyId", required = false) Long companyId,
                                     @RequestBody(required = false) ResourceLocationChangeRequest request,
                                     @RequestHeader(value = "Idempotency-Key", required = false)
                                     String idempotencyKey) {
        archiveService.changeLocation(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceArchivePermissions.OWNERSHIP + "')")
    @GetMapping("/{id}/ownership")
    public AjaxResult ownership(@PathVariable("id") Long id,
                                @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(archiveService.ownership(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceArchivePermissions.OWNERSHIP + "')")
    @Log(title = "资源归属变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/ownership")
    public AjaxResult changeOwnership(@PathVariable("id") Long id,
                                      @RequestParam(value = "companyId", required = false) Long companyId,
                                      @RequestBody(required = false) ResourceOwnershipChangeRequest request,
                                      @RequestHeader(value = "Idempotency-Key", required = false)
                                      String idempotencyKey) {
        archiveService.changeOwnership(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
