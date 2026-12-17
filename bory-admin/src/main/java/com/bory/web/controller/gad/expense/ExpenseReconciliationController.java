package com.bory.web.controller.gad.expense;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.gad.expense.finance.constants.ExpenseReconciliationPermissions;
import com.bory.gad.expense.finance.dto.ExpenseReconciliationActionRequest;
import com.bory.gad.expense.finance.dto.ExpenseReconciliationQuery;
import com.bory.gad.expense.finance.dto.ExpenseReconciliationRequest;
import com.bory.gad.expense.finance.service.IExpenseReconciliationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 财务对账记录接口（GAD-10 批次8C）：列表、详情、新增、确认、关闭。 */
@RestController
@RequestMapping("/gad/expense/reconciliation")
public class ExpenseReconciliationController extends BaseController {

    private final IExpenseReconciliationService reconciliationService;

    public ExpenseReconciliationController(IExpenseReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseReconciliationPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExpenseReconciliationQuery query) {
        return getDataTable(reconciliationService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseReconciliationPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(reconciliationService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseReconciliationPermissions.ADD + "')")
    @Log(title = "财务对账记录新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ExpenseReconciliationRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(reconciliationService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseReconciliationPermissions.CONFIRM + "')")
    @Log(title = "财务对账记录确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestParam(value = "reason", required = false) String reason,
                              @RequestBody(required = false) ExpenseReconciliationActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        ExpenseReconciliationActionRequest action = merge(companyId, reason, request);
        return AjaxResult.success(reconciliationService.confirm(action.getCompanyId(), id,
                action.getDifferenceReason(), action.getReason(), idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseReconciliationPermissions.CLOSE + "')")
    @Log(title = "财务对账记录关闭", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/close")
    public AjaxResult close(@PathVariable("id") Long id,
                            @RequestParam(value = "companyId", required = false) Long companyId,
                            @RequestParam(value = "reason", required = false) String reason,
                            @RequestBody(required = false) ExpenseReconciliationActionRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        ExpenseReconciliationActionRequest action = merge(companyId, reason, request);
        return AjaxResult.success(reconciliationService.close(action.getCompanyId(), id,
                action.getDifferenceReason(), action.getReason(), idempotencyKey));
    }

    private ExpenseReconciliationActionRequest merge(Long companyId, String reason,
                                                     ExpenseReconciliationActionRequest request) {
        ExpenseReconciliationActionRequest action = request == null
                ? new ExpenseReconciliationActionRequest() : request;
        if (companyId != null && action.getCompanyId() != null
                && !companyId.equals(action.getCompanyId())) {
            throw new ServiceException("请求体公司ID与路径公司ID不一致");
        }
        if (companyId != null && action.getCompanyId() == null) {
            action.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(action.getReason())) {
            action.setReason(reason);
        }
        return action;
    }
}
