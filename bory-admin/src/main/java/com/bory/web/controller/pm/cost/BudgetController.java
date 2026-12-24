package com.bory.web.controller.pm.cost;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pm.domain.ProjectBudget;
import com.bory.pm.domain.ProjectBudgetChange;
import com.bory.pm.domain.dto.BudgetAllocationSaveDTO;
import com.bory.pm.domain.dto.BudgetChangeDTO;
import com.bory.pm.domain.dto.BudgetSaveDTO;
import com.bory.pm.service.IBudgetService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 项目预算Controller
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/budget")
public class BudgetController extends BaseController
{
    private final IBudgetService budgetService;

    public BudgetController(IBudgetService budgetService)
    {
        this.budgetService = budgetService;
    }

    @PreAuthorize("@ss.hasPermi('pm:budget:list')")
    @GetMapping("/list")
    public TableDataInfo list(ProjectBudget query)
    {
        return getDataTable(budgetService.pageBudgets(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('pm:budget:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(budgetService.getBudgetDetail(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:budget:add')")
    @Log(title = "项目预算", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody BudgetSaveDTO dto)
    {
        Long id = budgetService.createBudget(dto);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:budget:edit')")
    @Log(title = "项目预算", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody BudgetSaveDTO dto)
    {
        return toAjax(budgetService.updateBudget(dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:budget:remove')")
    @Log(title = "项目预算", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        for (Long id : ids)
        {
            budgetService.deleteBudget(id);
        }
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('pm:budget:edit')")
    @Log(title = "项目预算生效", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/activate")
    public AjaxResult activate(@PathVariable Long id)
    {
        return toAjax(budgetService.activate(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:budget:edit')")
    @Log(title = "项目预算冻结", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/freeze")
    public AjaxResult freeze(@PathVariable Long id, @RequestParam(required = false) String reason)
    {
        return toAjax(budgetService.freeze(id, reason));
    }

    @PreAuthorize("@ss.hasPermi('pm:budget:allocation')")
    @Log(title = "项目预算分配", businessType = BusinessType.UPDATE)
    @PutMapping("/{budgetId}/allocation")
    public AjaxResult saveAllocations(@PathVariable Long budgetId,
                                      @Valid @RequestBody BudgetAllocationSaveDTO dto)
    {
        dto.setBudgetId(budgetId);
        return toAjax(budgetService.saveAllocations(dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:budget:change')")
    @Log(title = "项目预算调整", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/change")
    public AjaxResult change(@PathVariable Long id, @Valid @RequestBody BudgetChangeDTO dto)
    {
        Long changeId = budgetService.changeBudget(id, dto);
        return AjaxResult.success("调整成功", String.valueOf(changeId));
    }

    @PreAuthorize("@ss.hasPermi('pm:budget:query')")
    @GetMapping("/changes")
    public TableDataInfo changes(ProjectBudgetChange query)
    {
        return getDataTable(budgetService.pageChanges(startPage(), query));
    }
}
