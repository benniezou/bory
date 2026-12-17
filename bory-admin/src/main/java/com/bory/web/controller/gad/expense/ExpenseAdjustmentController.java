package com.bory.web.controller.gad.expense;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.expense.bill.constants.ExpenseAdjustmentPermissions;
import com.bory.gad.expense.bill.dto.ExpenseAdjustmentActionRequest;
import com.bory.gad.expense.bill.dto.ExpenseAdjustmentQuery;
import com.bory.gad.expense.bill.dto.ExpenseAdjustmentUpsertRequest;
import com.bory.gad.expense.bill.service.IExpenseAdjustmentService;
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

/** 行政费用调整冲销接口（GAD-10 批次8A）：列表、详情、新增、修改（仅 DRAFT）、确认、过账、取消。 */
@RestController
@RequestMapping("/gad/expense/adjustment")
public class ExpenseAdjustmentController extends BaseController {

    private final IExpenseAdjustmentService adjustmentService;

    public ExpenseAdjustmentController(IExpenseAdjustmentService adjustmentService) {
        this.adjustmentService = adjustmentService;
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAdjustmentPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExpenseAdjustmentQuery query) {
        return getDataTable(adjustmentService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAdjustmentPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(adjustmentService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAdjustmentPermissions.ADD + "')")
    @Log(title = "行政费用调整单新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ExpenseAdjustmentUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(adjustmentService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAdjustmentPermissions.EDIT + "')")
    @Log(title = "行政费用调整单修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ExpenseAdjustmentUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        adjustmentService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAdjustmentPermissions.CONFIRM + "')")
    @Log(title = "行政费用调整单确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestParam(value = "reason", required = false) String reason,
                              @RequestBody(required = false) ExpenseAdjustmentActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        ExpenseAdjustmentActionRequest actionRequest = mergeAction(companyId, reason, request);
        adjustmentService.confirm(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAdjustmentPermissions.POST + "')")
    @Log(title = "行政费用调整单过账", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/post")
    public AjaxResult post(@PathVariable("id") Long id,
                           @RequestParam(value = "companyId", required = false) Long companyId,
                           @RequestParam(value = "reason", required = false) String reason,
                           @RequestBody(required = false) ExpenseAdjustmentActionRequest request,
                           @RequestHeader(value = "Idempotency-Key", required = false)
                           String idempotencyKey) {
        ExpenseAdjustmentActionRequest actionRequest = mergeAction(companyId, reason, request);
        adjustmentService.post(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAdjustmentPermissions.CANCEL + "')")
    @Log(title = "行政费用调整单取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) ExpenseAdjustmentActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        ExpenseAdjustmentActionRequest actionRequest = mergeAction(companyId, reason, request);
        adjustmentService.cancel(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    private static ExpenseAdjustmentActionRequest mergeAction(Long companyId, String reason,
                                                              ExpenseAdjustmentActionRequest request) {
        ExpenseAdjustmentActionRequest actionRequest = request == null
                ? new ExpenseAdjustmentActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        return actionRequest;
    }
}
