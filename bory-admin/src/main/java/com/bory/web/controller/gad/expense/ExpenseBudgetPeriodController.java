package com.bory.web.controller.gad.expense;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.expense.base.constants.ExpenseBudgetPeriodPermissions;
import com.bory.gad.expense.base.dto.ExpenseBudgetPeriodQuery;
import com.bory.gad.expense.base.dto.ExpenseBudgetPeriodStatusRequest;
import com.bory.gad.expense.base.dto.ExpenseBudgetPeriodUpsertRequest;
import com.bory.gad.expense.base.service.IExpenseBudgetPeriodService;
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

/** 行政费用预算期间接口（GAD-10 批次8A）：列表、详情、新增、修改、状态流转（OPEN→CLOSED）。 */
@RestController
@RequestMapping("/gad/expense/budget-period")
public class ExpenseBudgetPeriodController extends BaseController {

    private final IExpenseBudgetPeriodService budgetPeriodService;

    public ExpenseBudgetPeriodController(IExpenseBudgetPeriodService budgetPeriodService) {
        this.budgetPeriodService = budgetPeriodService;
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetPeriodPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExpenseBudgetPeriodQuery query) {
        return getDataTable(budgetPeriodService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetPeriodPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(budgetPeriodService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetPeriodPermissions.ADD + "')")
    @Log(title = "行政费用预算期间新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ExpenseBudgetPeriodUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(budgetPeriodService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetPeriodPermissions.EDIT + "')")
    @Log(title = "行政费用预算期间修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ExpenseBudgetPeriodUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        budgetPeriodService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetPeriodPermissions.STATUS + "')")
    @Log(title = "行政费用预算期间状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) ExpenseBudgetPeriodStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        ExpenseBudgetPeriodStatusRequest statusRequest = request == null
                ? new ExpenseBudgetPeriodStatusRequest() : request;
        if (companyId != null && statusRequest.getCompanyId() == null) {
            statusRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(status) && !StringUtils.hasText(statusRequest.getStatus())) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(statusRequest.getReason())) {
            statusRequest.setReason(reason);
        }
        budgetPeriodService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
