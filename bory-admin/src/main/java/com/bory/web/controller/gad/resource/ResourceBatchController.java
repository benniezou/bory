package com.bory.web.controller.gad.resource;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.gad.resource.archive.constants.ResourceBatchPermissions;
import com.bory.gad.resource.archive.dto.ResourceBatchQuery;
import com.bory.gad.resource.archive.service.IResourceBatchService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 批量资源批次查询接口（GAD-03 批次4B：gad_resource_batch）。
 *
 * <p>批次表无 company_id，统一通过所属资源主档做公司隔离；批次写操作由建档确认/分配/借还业务驱动。
 */
@RestController
@RequestMapping("/gad/resource/batch")
public class ResourceBatchController extends BaseController {

    private final IResourceBatchService batchService;

    public ResourceBatchController(IResourceBatchService batchService) {
        this.batchService = batchService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceBatchPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceBatchQuery query) {
        return getDataTable(batchService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceBatchPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(batchService.detail(companyId, id));
    }
}
