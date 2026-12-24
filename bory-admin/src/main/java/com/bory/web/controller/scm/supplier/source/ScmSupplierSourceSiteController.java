package com.bory.web.controller.scm.supplier.source;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.source.dto.ScmSupplierSourceDtos;
import com.bory.scm.supplier.source.service.IScmSupplierSourceSiteService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * SCM G03 生产地点接口。
 */
@RestController
@RequestMapping("/scm/supplier/source/site")
public class ScmSupplierSourceSiteController extends BaseController
{
    private final IScmSupplierSourceSiteService siteService;

    public ScmSupplierSourceSiteController(IScmSupplierSourceSiteService siteService)
    {
        this.siteService = siteService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:source:site:list')")
    @GetMapping("/list")
    public TableDataInfo list(ScmSupplierSourceDtos.SiteQuery query)
    {
        return getDataTable(siteService.page(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:source:site:query')")
    @GetMapping("/{siteId}")
    public AjaxResult getInfo(@PathVariable Long siteId)
    {
        return success(siteService.detail(siteId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:source:site:query')")
    @GetMapping("/{siteId}/versions")
    public AjaxResult listVersions(@PathVariable Long siteId)
    {
        return success(siteService.listVersions(siteId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:source:site:add')")
    @RepeatSubmit(interval = 5000, message = "生产地点正在保存，请勿重复提交")
    @Log(title = "SCM生产地点", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ScmSupplierSourceDtos.SiteSaveRequest request)
    {
        return success(siteService.create(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:source:site:edit')")
    @RepeatSubmit(interval = 5000, message = "生产地点正在保存，请勿重复提交")
    @Log(title = "SCM生产地点", businessType = BusinessType.UPDATE)
    @PutMapping("/{siteId}")
    public AjaxResult edit(@PathVariable Long siteId,
            @Valid @RequestBody ScmSupplierSourceDtos.SiteSaveRequest request)
    {
        return success(siteService.update(siteId, request, getUserId()));
    }
}
