package com.bory.web.controller.scm.supplier.master;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.master.dto.ScmSupplierMasterDtos;
import com.bory.scm.supplier.master.service.IScmSupplierMasterService;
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
 * SCM G01 供应商主档接口。
 */
@RestController
@RequestMapping("/scm/supplier/master")
public class ScmSupplierMasterController extends BaseController
{
    private final IScmSupplierMasterService masterService;

    public ScmSupplierMasterController(IScmSupplierMasterService masterService)
    {
        this.masterService = masterService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:info:list')")
    @GetMapping("/list")
    public TableDataInfo list(ScmSupplierMasterDtos.Query query)
    {
        return getDataTable(masterService.page(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:info:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(masterService.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('supplier:info:add')")
    @RepeatSubmit(interval = 5000, message = "供应商正在保存，请勿重复提交")
    @Log(title = "SCM供应商主档", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ScmSupplierMasterDtos.SaveRequest request)
    {
        return success(masterService.create(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:info:edit')")
    @RepeatSubmit(interval = 5000, message = "供应商正在保存，请勿重复提交")
    @Log(title = "SCM供应商主档", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public AjaxResult edit(@PathVariable Long id, @Valid @RequestBody ScmSupplierMasterDtos.SaveRequest request)
    {
        return success(masterService.update(id, request, getUserId()));
    }
}
