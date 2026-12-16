package com.bory.web.controller.pm.cost;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProjectCostRecord;
import com.bory.pm.domain.vo.PmBudgetUsageVO;
import com.bory.pm.service.IPmCostService;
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
 * 项目成本Controller
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/cost")
public class PmCostController extends BaseController
{
    private final IPmCostService costService;

    public PmCostController(IPmCostService costService)
    {
        this.costService = costService;
    }

    @PreAuthorize("@ss.hasPermi('pm:cost:list')")
    @GetMapping("/list")
    public TableDataInfo list(PmProjectCostRecord query,
                              @RequestParam(required = false) String beginDate,
                              @RequestParam(required = false) String endDate)
    {
        return getDataTable(costService.pageCosts(startPage(), query, beginDate, endDate));
    }

    @PreAuthorize("@ss.hasPermi('pm:cost:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(costService.getCostById(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:cost:add')")
    @Log(title = "项目成本", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody PmProjectCostRecord cost)
    {
        Long id = costService.createCost(cost);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:cost:edit')")
    @Log(title = "项目成本", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody PmProjectCostRecord cost)
    {
        return toAjax(costService.updateCost(cost));
    }

    @PreAuthorize("@ss.hasPermi('pm:cost:remove')")
    @Log(title = "项目成本", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(costService.deleteCosts(ids));
    }

    @PreAuthorize("@ss.hasPermi('pm:cost:confirm')")
    @Log(title = "项目成本确认", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable Long id)
    {
        PmProjectCostRecord cost = costService.getCostById(id);
        if (!costService.confirmCost(id))
        {
            return toAjax(false);
        }
        // Q117 成本录入侧软阈值提示：确认不因超支被阻断，仅随响应返回预算用量
        PmBudgetUsageVO usage = costService.budgetUsage(cost.getProjectId());
        String msg = PmConstants.BUDGET_USAGE_WARN.equals(usage.getLevel())
                || PmConstants.BUDGET_USAGE_OVER.equals(usage.getLevel())
                ? "确认成功；" + usage.getMessage() : "确认成功";
        AjaxResult result = AjaxResult.success(msg);
        result.put("budgetUsage", usage);
        return result;
    }

    @PreAuthorize("@ss.hasPermi('pm:cost:list')")
    @GetMapping("/budget-usage/{projectId}")
    public AjaxResult budgetUsage(@PathVariable Long projectId)
    {
        return success(costService.budgetUsage(projectId));
    }

    @PreAuthorize("@ss.hasPermi('pm:cost:void')")
    @Log(title = "项目成本作废", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/void")
    public AjaxResult voidCost(@PathVariable Long id, @RequestParam(required = false) String reason)
    {
        return toAjax(costService.voidCost(id, reason));
    }
}
