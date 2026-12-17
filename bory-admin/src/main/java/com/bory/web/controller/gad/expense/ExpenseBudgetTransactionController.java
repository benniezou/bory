package com.bory.web.controller.gad.expense;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.expense.budget.constants.ExpenseBudgetTransactionPermissions;
import com.bory.gad.expense.budget.dto.ExpenseBudgetTransactionCreateRequest;
import com.bory.gad.expense.budget.dto.ExpenseBudgetTransactionQuery;
import com.bory.gad.expense.budget.service.IExpenseBudgetTransactionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 预算流水接口（GAD-10 批次8B）：列表、详情、登记（按 idempotencyKey 幂等并原子更新预算余额）。 */
@RestController
@RequestMapping("/gad/expense/budget-transaction")
public class ExpenseBudgetTransactionController extends BaseController {

    private final IExpenseBudgetTransactionService transactionService;

    public ExpenseBudgetTransactionController(IExpenseBudgetTransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetTransactionPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExpenseBudgetTransactionQuery query) {
        return getDataTable(transactionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetTransactionPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(transactionService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetTransactionPermissions.ADD + "')")
    @Log(title = "预算流水登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ExpenseBudgetTransactionCreateRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(transactionService.create(request, idempotencyKey));
    }
}
