package com.bory.web.controller.gad.affair;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.affair.catalog.constants.ServiceCatalogPermissions;
import com.bory.gad.affair.catalog.dto.ServiceCatalogActionRequest;
import com.bory.gad.affair.catalog.dto.ServiceItemQuery;
import com.bory.gad.affair.catalog.dto.ServiceItemRequirementInput;
import com.bory.gad.affair.catalog.dto.ServiceItemUpsertRequest;
import com.bory.gad.affair.catalog.service.IServiceItemService;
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

import java.util.List;

/**
 * 行政服务项目接口（GAD-09.2）。
 *
 * <p>服务项目挂靠启用中的同公司分类；办理要求按项目整体替换，写操作需 item:requirement 权限。
 */
@RestController
@RequestMapping("/gad/affair/service-item")
public class AffairServiceItemController extends BaseController {

    private final IServiceItemService itemService;

    public AffairServiceItemController(IServiceItemService itemService) {
        this.itemService = itemService;
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceCatalogPermissions.ITEM_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ServiceItemQuery query) {
        return getDataTable(itemService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceCatalogPermissions.ITEM_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(itemService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceCatalogPermissions.ITEM_QUERY + "')")
    @GetMapping("/{id}/requirements")
    public AjaxResult requirements(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(itemService.requirements(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceCatalogPermissions.ITEM_ADD + "')")
    @Log(title = "行政服务项目新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ServiceItemUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(itemService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceCatalogPermissions.ITEM_EDIT + "')")
    @Log(title = "行政服务项目修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ServiceItemUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        itemService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceCatalogPermissions.ITEM_STATUS + "')")
    @Log(title = "行政服务项目启用", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/enable")
    public AjaxResult enable(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) ServiceCatalogActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        itemService.enable(companyId, id, reasonOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceCatalogPermissions.ITEM_STATUS + "')")
    @Log(title = "行政服务项目停用", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/disable")
    public AjaxResult disable(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) ServiceCatalogActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        itemService.disable(companyId, id, reasonOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceCatalogPermissions.ITEM_REQUIREMENT + "')")
    @Log(title = "行政服务项目办理要求维护", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/requirements")
    public AjaxResult replaceRequirements(@PathVariable("id") Long id,
                                          @RequestParam("companyId") Long companyId,
                                          @RequestBody List<ServiceItemRequirementInput> requirements,
                                          @RequestHeader(value = "Idempotency-Key", required = false)
                                          String idempotencyKey) {
        itemService.replaceRequirements(companyId, id, requirements, idempotencyKey);
        return AjaxResult.success();
    }

    private static String reasonOf(ServiceCatalogActionRequest request) {
        if (request == null) {
            return null;
        }
        return request.getReason() != null ? request.getReason() : request.getComment();
    }
}
