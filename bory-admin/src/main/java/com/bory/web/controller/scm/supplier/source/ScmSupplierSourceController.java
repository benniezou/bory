package com.bory.web.controller.scm.supplier.source;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.source.dto.ScmSupplierSourceDtos;
import com.bory.scm.supplier.source.service.IScmSupplierSourceService;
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
 * SCM G03 生产来源主体接口。
 */
@RestController
@RequestMapping("/scm/supplier/source")
public class ScmSupplierSourceController extends BaseController
{
    private final IScmSupplierSourceService sourceService;

    public ScmSupplierSourceController(IScmSupplierSourceService sourceService)
    {
        this.sourceService = sourceService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:source:list')")
    @GetMapping("/list")
    public TableDataInfo list(ScmSupplierSourceDtos.Query query)
    {
        return getDataTable(sourceService.page(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:source:query')")
    @GetMapping("/{sourceId}")
    public AjaxResult getInfo(@PathVariable Long sourceId)
    {
        return success(sourceService.detail(sourceId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:source:query')")
    @GetMapping("/{sourceId}/versions")
    public AjaxResult listVersions(@PathVariable Long sourceId)
    {
        return success(sourceService.listVersions(sourceId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:source:add')")
    @RepeatSubmit(interval = 5000, message = "生产来源主体正在保存，请勿重复提交")
    @Log(title = "SCM生产来源主体", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ScmSupplierSourceDtos.SaveRequest request)
    {
        return success(sourceService.create(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:source:edit')")
    @RepeatSubmit(interval = 5000, message = "生产来源主体正在保存，请勿重复提交")
    @Log(title = "SCM生产来源主体", businessType = BusinessType.UPDATE)
    @PutMapping("/{sourceId}")
    public AjaxResult edit(@PathVariable Long sourceId,
            @Valid @RequestBody ScmSupplierSourceDtos.SaveRequest request)
    {
        return success(sourceService.update(sourceId, request, getUserId()));
    }
}
