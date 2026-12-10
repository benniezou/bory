package com.bory.web.controller.fms.base;

import java.util.List;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.fms.domain.FmTaxCode;
import com.bory.fms.service.IFmTaxCodeService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 税码档案 */
@RestController
@RequestMapping("/fms/base/tax")
public class FmTaxCodeController extends BaseController
{
    private final IFmTaxCodeService taxCodeService;

    public FmTaxCodeController(IFmTaxCodeService taxCodeService)
    {
        this.taxCodeService = taxCodeService;
    }

    @PreAuthorize("@ss.hasPermi('fms:tax:list')")
    @GetMapping("/list")
    public TableDataInfo list(FmTaxCode query)
    {
        return getDataTable(taxCodeService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('fms:tax:list')")
    @GetMapping("/enabled")
    public AjaxResult enabled()
    {
        List<FmTaxCode> list = taxCodeService.selectEnabledList();
        return success(list);
    }

    @PreAuthorize("@ss.hasPermi('fms:tax:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(taxCodeService.selectById(id));
    }

    @PreAuthorize("@ss.hasPermi('fms:tax:add')")
    @Log(title = "税码档案", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody FmTaxCode taxCode)
    {
        return success(taxCodeService.create(taxCode));
    }

    @PreAuthorize("@ss.hasPermi('fms:tax:edit')")
    @Log(title = "税码档案", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody FmTaxCode taxCode)
    {
        taxCodeService.update(taxCode);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:tax:remove')")
    @Log(title = "税码档案", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        taxCodeService.delete(id);
        return success();
    }
}
