package com.bory.web.controller.gad.expense;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.expense.allocation.constants.ExpenseAllocationPermissions;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationActionRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationQuery;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationUpsertRequest;
import com.bory.gad.expense.allocation.service.IExpenseAllocationService;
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

/** 费用分摊单接口（GAD-10 批次8B）：列表、详情、新增、修改、校验、重算、确认、取消。 */
@RestController
@RequestMapping("/gad/expense/allocation")
public class ExpenseAllocationController extends BaseController {

    private final IExpenseAllocationService allocationService;

    public ExpenseAllocationController(IExpenseAllocationService allocationService) {
        this.allocationService = allocationService;
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExpenseAllocationQuery query) {
        return getDataTable(allocationService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(allocationService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationPermissions.ADD + "')")
    @Log(title = "费用分摊单新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ExpenseAllocationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(allocationService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationPermissions.EDIT + "')")
    @Log(title = "费用分摊单修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ExpenseAllocationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        allocationService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationPermissions.VALIDATE + "')")
    @PostMapping("/{id}/validate")
    public AjaxResult validate(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(allocationService.validate(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationPermissions.RECALC + "')")
    @Log(title = "费用分摊单重算", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/recalc")
    public AjaxResult recalc(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) ExpenseAllocationActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(allocationService.recalc(companyId, id,
                merge(companyId, reason, request), idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationPermissions.CONFIRM + "')")
    @Log(title = "费用分摊单确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestParam(value = "reason", required = false) String reason,
                              @RequestBody(required = false) ExpenseAllocationActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        allocationService.confirm(companyId, id, merge(companyId, reason, request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationPermissions.CANCEL + "')")
    @Log(title = "费用分摊单取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) ExpenseAllocationActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        allocationService.cancel(companyId, id, merge(companyId, reason, request), idempotencyKey);
        return AjaxResult.success();
    }

    private ExpenseAllocationActionRequest merge(Long companyId, String reason,
                                                 ExpenseAllocationActionRequest request) {
        ExpenseAllocationActionRequest actionRequest = request == null
                ? new ExpenseAllocationActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        return actionRequest;
    }
}
