package com.bory.web.controller.fms.base;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.fms.domain.FmAccountingPolicy;
import com.bory.fms.service.IFmAccountingPolicyService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 核算政策 */
@RestController
@RequestMapping("/fms/base/policy")
public class FmAccountingPolicyController extends BaseController
{
    private final IFmAccountingPolicyService policyService;

    public FmAccountingPolicyController(IFmAccountingPolicyService policyService)
    {
        this.policyService = policyService;
    }

    @PreAuthorize("@ss.hasPermi('fms:policy:list')")
    @GetMapping("/list")
    public TableDataInfo list(FmAccountingPolicy query)
    {
        return getDataTable(policyService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('fms:policy:list')")
    @GetMapping("/enabled")
    public AjaxResult enabled()
    {
        return success(policyService.selectEnabledList());
    }

    @PreAuthorize("@ss.hasPermi('fms:policy:add')")
    @Log(title = "核算政策", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody FmAccountingPolicy policy)
    {
        return success(policyService.create(policy));
    }

    @PreAuthorize("@ss.hasPermi('fms:policy:edit')")
    @Log(title = "核算政策", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody FmAccountingPolicy policy)
    {
        policyService.update(policy);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:policy:remove')")
    @Log(title = "核算政策", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        policyService.delete(id);
        return success();
    }
}
