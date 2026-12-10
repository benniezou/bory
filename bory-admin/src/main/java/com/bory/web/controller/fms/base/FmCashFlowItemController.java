package com.bory.web.controller.fms.base;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.fms.domain.FmCashFlowItem;
import com.bory.fms.service.IFmCashFlowItemService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 现金流量项目 */
@RestController
@RequestMapping("/fms/base/cashflow")
public class FmCashFlowItemController extends BaseController
{
    private final IFmCashFlowItemService cashFlowItemService;

    public FmCashFlowItemController(IFmCashFlowItemService cashFlowItemService)
    {
        this.cashFlowItemService = cashFlowItemService;
    }

    @PreAuthorize("@ss.hasPermi('fms:cashflow:list')")
    @GetMapping("/list")
    public TableDataInfo list(FmCashFlowItem query)
    {
        return getDataTable(cashFlowItemService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('fms:cashflow:list')")
    @GetMapping("/enabled")
    public AjaxResult enabled()
    {
        return success(cashFlowItemService.selectEnabledList());
    }

    @PreAuthorize("@ss.hasPermi('fms:cashflow:add')")
    @Log(title = "现金流量项目", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody FmCashFlowItem item)
    {
        return success(cashFlowItemService.create(item));
    }

    @PreAuthorize("@ss.hasPermi('fms:cashflow:edit')")
    @Log(title = "现金流量项目", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody FmCashFlowItem item)
    {
        cashFlowItemService.update(item);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:cashflow:remove')")
    @Log(title = "现金流量项目", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        cashFlowItemService.delete(id);
        return success();
    }
}
