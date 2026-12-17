package com.bory.web.controller.gad.expense;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.expense.bill.constants.ExpenseBillPermissions;
import com.bory.gad.expense.bill.dto.ExpenseBillActionRequest;
import com.bory.gad.expense.bill.dto.ExpenseBillQuery;
import com.bory.gad.expense.bill.dto.ExpenseBillSourceQuery;
import com.bory.gad.expense.bill.dto.ExpenseBillUpsertRequest;
import com.bory.gad.expense.bill.service.IExpenseBillService;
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

/**
 * 行政费用单接口（GAD-10 批次8A）：列表、详情、直接/来源归集创建、来源幂等校验、修改（仅 DRAFT）、
 * 提交、审核通过/驳回/退回、作废、过账、关闭。
 */
@RestController
@RequestMapping("/gad/expense/bill")
public class ExpenseBillController extends BaseController {

    private final IExpenseBillService billService;

    public ExpenseBillController(IExpenseBillService billService) {
        this.billService = billService;
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExpenseBillQuery query) {
        return getDataTable(billService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(billService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillPermissions.QUERY + "')")
    @GetMapping("/source-check")
    public AjaxResult sourceCheck(ExpenseBillSourceQuery query) {
        return AjaxResult.success(billService.checkSource(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillPermissions.ADD + "')")
    @Log(title = "行政费用单新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ExpenseBillUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(billService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillPermissions.ADD + "')")
    @Log(title = "行政费用单来源归集创建", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/from-source")
    public AjaxResult createFromSource(@RequestBody ExpenseBillUpsertRequest request,
                                       @RequestHeader(value = "Idempotency-Key", required = false)
                                       String idempotencyKey) {
        return AjaxResult.success(billService.createFromSource(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillPermissions.EDIT + "')")
    @Log(title = "行政费用单修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ExpenseBillUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        billService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillPermissions.SUBMIT + "')")
    @Log(title = "行政费用单提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) ExpenseBillActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        ExpenseBillActionRequest actionRequest = mergeAction(companyId, reason, request);
        billService.submit(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillPermissions.APPROVE + "')")
    @Log(title = "行政费用单审核通过", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/approve")
    public AjaxResult approve(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestParam(value = "reason", required = false) String reason,
                              @RequestBody(required = false) ExpenseBillActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        ExpenseBillActionRequest actionRequest = mergeAction(companyId, reason, request);
        billService.approve(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillPermissions.REJECT + "')")
    @Log(title = "行政费用单驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) ExpenseBillActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        ExpenseBillActionRequest actionRequest = mergeAction(companyId, reason, request);
        billService.reject(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillPermissions.RETURN + "')")
    @Log(title = "行政费用单退回修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/return")
    public AjaxResult returnForRevision(@PathVariable("id") Long id,
                                        @RequestParam(value = "companyId", required = false) Long companyId,
                                        @RequestParam(value = "reason", required = false) String reason,
                                        @RequestBody(required = false) ExpenseBillActionRequest request,
                                        @RequestHeader(value = "Idempotency-Key", required = false)
                                        String idempotencyKey) {
        ExpenseBillActionRequest actionRequest = mergeAction(companyId, reason, request);
        billService.returnForRevision(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillPermissions.CANCEL + "')")
    @Log(title = "行政费用单作废", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) ExpenseBillActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        ExpenseBillActionRequest actionRequest = mergeAction(companyId, reason, request);
        billService.cancel(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillPermissions.POST + "')")
    @Log(title = "行政费用单过账", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/post")
    public AjaxResult post(@PathVariable("id") Long id,
                           @RequestParam(value = "companyId", required = false) Long companyId,
                           @RequestParam(value = "reason", required = false) String reason,
                           @RequestBody(required = false) ExpenseBillActionRequest request,
                           @RequestHeader(value = "Idempotency-Key", required = false)
                           String idempotencyKey) {
        ExpenseBillActionRequest actionRequest = mergeAction(companyId, reason, request);
        billService.post(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillPermissions.CLOSE + "')")
    @Log(title = "行政费用单关闭", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/close")
    public AjaxResult close(@PathVariable("id") Long id,
                            @RequestParam(value = "companyId", required = false) Long companyId,
                            @RequestParam(value = "reason", required = false) String reason,
                            @RequestBody(required = false) ExpenseBillActionRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        ExpenseBillActionRequest actionRequest = mergeAction(companyId, reason, request);
        billService.close(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    private static ExpenseBillActionRequest mergeAction(Long companyId, String reason,
                                                        ExpenseBillActionRequest request) {
        ExpenseBillActionRequest actionRequest = request == null
                ? new ExpenseBillActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        return actionRequest;
    }
}
