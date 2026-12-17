package com.bory.web.controller.gad.expense;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.expense.base.constants.ExpensePolicyPermissions;
import com.bory.gad.expense.base.dto.ExpensePolicyQuery;
import com.bory.gad.expense.base.dto.ExpensePolicyStatusRequest;
import com.bory.gad.expense.base.dto.ExpensePolicyUpsertRequest;
import com.bory.gad.expense.base.dto.ExpensePolicyVersionRequest;
import com.bory.gad.expense.base.service.IExpensePolicyService;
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

/** 行政费用政策接口（GAD-10 批次8A）：列表、详情、新增、修改、状态流转、版本升级。 */
@RestController
@RequestMapping("/gad/expense/policy")
public class ExpensePolicyController extends BaseController {

    private final IExpensePolicyService policyService;

    public ExpensePolicyController(IExpensePolicyService policyService) {
        this.policyService = policyService;
    }

    @PreAuthorize("@ss.hasPermi('" + ExpensePolicyPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExpensePolicyQuery query) {
        return getDataTable(policyService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpensePolicyPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(policyService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpensePolicyPermissions.ADD + "')")
    @Log(title = "行政费用政策新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ExpensePolicyUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(policyService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpensePolicyPermissions.EDIT + "')")
    @Log(title = "行政费用政策修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ExpensePolicyUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        policyService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpensePolicyPermissions.STATUS + "')")
    @Log(title = "行政费用政策状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) ExpensePolicyStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        ExpensePolicyStatusRequest statusRequest = request == null
                ? new ExpensePolicyStatusRequest() : request;
        if (companyId != null && statusRequest.getCompanyId() == null) {
            statusRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(status) && !StringUtils.hasText(statusRequest.getStatus())) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(statusRequest.getReason())) {
            statusRequest.setReason(reason);
        }
        policyService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpensePolicyPermissions.VERSION + "')")
    @Log(title = "行政费用政策版本升级", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{id}/new-version")
    public AjaxResult newVersion(@PathVariable("id") Long id,
                                 @RequestParam(value = "companyId", required = false) Long companyId,
                                 @RequestParam(value = "reason", required = false) String reason,
                                 @RequestBody(required = false) ExpensePolicyVersionRequest request,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        ExpensePolicyVersionRequest versionRequest = request == null
                ? new ExpensePolicyVersionRequest() : request;
        if (companyId != null && versionRequest.getCompanyId() == null) {
            versionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(versionRequest.getReason())) {
            versionRequest.setReason(reason);
        }
        return AjaxResult.success(policyService.newVersion(companyId, id, versionRequest,
                idempotencyKey));
    }
}
