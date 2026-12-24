package com.bory.web.controller.scm.supplier.site;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.site.dto.ScmSupplierSiteDtos;
import com.bory.scm.supplier.site.service.IScmSupplierSiteService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * SCM G02 供应商地点接口。
 */
@RestController
@RequestMapping("/scm/supplier/site")
public class ScmSupplierSiteController extends BaseController
{
    private final IScmSupplierSiteService siteService;

    public ScmSupplierSiteController(IScmSupplierSiteService siteService)
    {
        this.siteService = siteService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:site:list')")
    @GetMapping("/list")
    public TableDataInfo list(ScmSupplierSiteDtos.Query query)
    {
        return getDataTable(siteService.page(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:site:query')")
    @GetMapping("/{siteId}")
    public AjaxResult getInfo(@PathVariable Long siteId)
    {
        return success(siteService.detail(siteId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:site:query')")
    @GetMapping("/{siteId}/versions")
    public AjaxResult listVersions(@PathVariable Long siteId)
    {
        return success(siteService.listVersions(siteId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:site:query')")
    @GetMapping("/{siteId}/usages")
    public AjaxResult listUsages(@PathVariable Long siteId,
            @RequestParam(defaultValue = "false") boolean includeHistory)
    {
        return success(siteService.listUsages(siteId, includeHistory));
    }

    @PreAuthorize("@ss.hasPermi('supplier:site:add')")
    @RepeatSubmit(interval = 5000, message = "供应商地点正在保存，请勿重复提交")
    @Log(title = "SCM供应商地点", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ScmSupplierSiteDtos.SaveRequest request)
    {
        return success(siteService.create(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:site:edit')")
    @RepeatSubmit(interval = 5000, message = "供应商地点正在保存，请勿重复提交")
    @Log(title = "SCM供应商地点", businessType = BusinessType.UPDATE)
    @PutMapping("/{siteId}")
    public AjaxResult edit(@PathVariable Long siteId,
            @Valid @RequestBody ScmSupplierSiteDtos.SaveRequest request)
    {
        return success(siteService.update(siteId, request, getUserId()));
    }
}
