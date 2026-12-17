package com.bory.web.controller.gad.expense;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.expense.budget.constants.ExpenseBudgetAdjustmentPermissions;
import com.bory.gad.expense.budget.dto.ExpenseBudgetAdjustmentActionRequest;
import com.bory.gad.expense.budget.dto.ExpenseBudgetAdjustmentQuery;
import com.bory.gad.expense.budget.dto.ExpenseBudgetAdjustmentUpsertRequest;
import com.bory.gad.expense.budget.service.IExpenseBudgetAdjustmentService;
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

/** 预算调整单接口（GAD-10 批次8B）：列表、详情、新增、修改、确认（原子更新预算）、取消。 */
@RestController
@RequestMapping("/gad/expense/budget-adjustment")
public class ExpenseBudgetAdjustmentController extends BaseController {

    private final IExpenseBudgetAdjustmentService adjustmentService;

    public ExpenseBudgetAdjustmentController(IExpenseBudgetAdjustmentService adjustmentService) {
        this.adjustmentService = adjustmentService;
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetAdjustmentPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExpenseBudgetAdjustmentQuery query) {
        return getDataTable(adjustmentService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetAdjustmentPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(adjustmentService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetAdjustmentPermissions.ADD + "')")
    @Log(title = "预算调整单新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ExpenseBudgetAdjustmentUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(adjustmentService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetAdjustmentPermissions.EDIT + "')")
    @Log(title = "预算调整单修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ExpenseBudgetAdjustmentUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        adjustmentService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetAdjustmentPermissions.CONFIRM + "')")
    @Log(title = "预算调整单确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestParam(value = "reason", required = false) String reason,
                              @RequestBody(required = false) ExpenseBudgetAdjustmentActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        adjustmentService.confirm(companyId, id, merge(companyId, reason, request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBudgetAdjustmentPermissions.CANCEL + "')")
    @Log(title = "预算调整单取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) ExpenseBudgetAdjustmentActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        adjustmentService.cancel(companyId, id, merge(companyId, reason, request), idempotencyKey);
        return AjaxResult.success();
    }

    private ExpenseBudgetAdjustmentActionRequest merge(Long companyId, String reason,
                                                       ExpenseBudgetAdjustmentActionRequest request) {
        ExpenseBudgetAdjustmentActionRequest actionRequest = request == null
                ? new ExpenseBudgetAdjustmentActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        return actionRequest;
    }
}
