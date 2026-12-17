package com.bory.web.controller.gad.expense;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.expense.budget.constants.ExpenseBudgetPermissions;
import com.bory.gad.expense.budget.dto.ExpenseBudgetActionRequest;
import com.bory.gad.expense.budget.dto.ExpenseBudgetQuery;
import com.bory.gad.expense.budget.dto.ExpenseBudgetStatusRequest;
import com.bory.gad.expense.budget.dto.ExpenseBudgetUpsertRequest;
import com.bory.gad.expense.budget.service.IExpenseBudgetService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 行政费用预算接口（GAD-10 批次8B）：列表、详情、新增、修改、状态流转、可用金额重算。 */
@RestController
@RequestMapping("/gad/expense/budget")
public class ExpenseBudgetController extends BaseController {

    private final IExpenseBudgetService budgetService;

    public ExpenseBudgetController(IExpenseBudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExpenseBudgetQuery query) {
        return getDataTable(budgetService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(budgetService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetPermissions.ADD + "')")
    @Log(title = "行政费用预算新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ExpenseBudgetUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(budgetService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetPermissions.EDIT + "')")
    @Log(title = "行政费用预算修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ExpenseBudgetUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        budgetService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetPermissions.STATUS + "')")
    @Log(title = "行政费用预算状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) ExpenseBudgetStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        ExpenseBudgetStatusRequest statusRequest = request == null
                ? new ExpenseBudgetStatusRequest() : request;
        if (companyId != null && statusRequest.getCompanyId() == null) {
            statusRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(status) && !StringUtils.hasText(statusRequest.getStatus())) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(statusRequest.getReason())) {
            statusRequest.setReason(reason);
        }
        budgetService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetPermissions.RECALC + "')")
    @Log(title = "行政费用预算重算", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/recalc")
    public AjaxResult recalc(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) ExpenseBudgetActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        ExpenseBudgetActionRequest actionRequest = request == null
                ? new ExpenseBudgetActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        return AjaxResult.success(budgetService.recalc(companyId, id, actionRequest,
                idempotencyKey));
    }
}
