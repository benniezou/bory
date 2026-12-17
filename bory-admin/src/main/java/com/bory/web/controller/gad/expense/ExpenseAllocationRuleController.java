package com.bory.web.controller.gad.expense;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.expense.allocation.constants.ExpenseAllocationRulePermissions;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRulePreviewRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRuleQuery;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRuleStatusRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRuleUpsertRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRuleVersionRequest;
import com.bory.gad.expense.allocation.service.IExpenseAllocationRuleService;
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

/** 费用分摊规则接口（GAD-10 批次8B）：列表、详情、新增、修改、状态流转、版本升级、试算预览。 */
@RestController
@RequestMapping("/gad/expense/allocation-rule")
public class ExpenseAllocationRuleController extends BaseController {

    private final IExpenseAllocationRuleService ruleService;

    public ExpenseAllocationRuleController(IExpenseAllocationRuleService ruleService) {
        this.ruleService = ruleService;
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationRulePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExpenseAllocationRuleQuery query) {
        return getDataTable(ruleService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationRulePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(ruleService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationRulePermissions.ADD + "')")
    @Log(title = "费用分摊规则新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ExpenseAllocationRuleUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(ruleService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationRulePermissions.EDIT + "')")
    @Log(title = "费用分摊规则修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ExpenseAllocationRuleUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        ruleService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationRulePermissions.STATUS + "')")
    @Log(title = "费用分摊规则状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) ExpenseAllocationRuleStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        ExpenseAllocationRuleStatusRequest statusRequest = request == null
                ? new ExpenseAllocationRuleStatusRequest() : request;
        if (companyId != null && statusRequest.getCompanyId() == null) {
            statusRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(status) && !StringUtils.hasText(statusRequest.getStatus())) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(statusRequest.getReason())) {
            statusRequest.setReason(reason);
        }
        ruleService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationRulePermissions.VERSION + "')")
    @Log(title = "费用分摊规则升级版本", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{id}/version")
    public AjaxResult createVersion(@PathVariable("id") Long id,
                                    @RequestParam(value = "companyId", required = false) Long companyId,
                                    @RequestParam(value = "reason", required = false) String reason,
                                    @RequestBody(required = false) ExpenseAllocationRuleVersionRequest request,
                                    @RequestHeader(value = "Idempotency-Key", required = false)
                                    String idempotencyKey) {
        ExpenseAllocationRuleVersionRequest versionRequest = request == null
                ? new ExpenseAllocationRuleVersionRequest() : request;
        if (companyId != null && versionRequest.getCompanyId() == null) {
            versionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(versionRequest.getReason())) {
            versionRequest.setReason(reason);
        }
        return AjaxResult.success(ruleService.createVersion(companyId, id, versionRequest,
                idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationRulePermissions.PREVIEW + "')")
    @PostMapping("/{id}/preview")
    public AjaxResult preview(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody ExpenseAllocationRulePreviewRequest request) {
        return AjaxResult.success(ruleService.preview(companyId, id, request));
    }
}
