package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.exchange.constants.ResourceQueryProfilePermissions;
import com.bory.gad.resource.exchange.dto.ResourceQueryProfileQuery;
import com.bory.gad.resource.exchange.dto.ResourceQueryProfileUpsertRequest;
import com.bory.gad.resource.exchange.service.IResourceQueryProfileService;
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
 * 办公资源个人查询方案接口（GAD-03 批次4C2：gad_resource_query_profile）。
 *
 * <p>同一公司同一员工下方案编码唯一；默认方案唯一，设置默认或新增/编辑默认方案时自动清除该员工其它默认标记；
 * 方案允许物理删除（默认方案亦可删除）。
 */
@RestController
@RequestMapping("/gad/resource/query-profile")
public class ResourceQueryProfileController extends BaseController {

    private final IResourceQueryProfileService queryProfileService;

    public ResourceQueryProfileController(IResourceQueryProfileService queryProfileService) {
        this.queryProfileService = queryProfileService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceQueryProfilePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceQueryProfileQuery query) {
        return getDataTable(queryProfileService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceQueryProfilePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(queryProfileService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceQueryProfilePermissions.ADD + "')")
    @Log(title = "资源查询方案新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceQueryProfileUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(queryProfileService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceQueryProfilePermissions.EDIT + "')")
    @Log(title = "资源查询方案修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ResourceQueryProfileUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        queryProfileService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceQueryProfilePermissions.DELETE + "')")
    @Log(title = "资源查询方案删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult delete(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        queryProfileService.delete(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceQueryProfilePermissions.DEFAULT + "')")
    @Log(title = "资源查询方案设为默认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/default")
    public AjaxResult setDefault(@PathVariable("id") Long id,
                                 @RequestParam(value = "companyId", required = false) Long companyId,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        queryProfileService.setDefault(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }
}
