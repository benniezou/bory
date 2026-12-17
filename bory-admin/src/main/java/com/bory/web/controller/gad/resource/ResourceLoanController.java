package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.usage.constants.ResourceLoanPermissions;
import com.bory.gad.resource.usage.dto.ResourceLoanActionRequest;
import com.bory.gad.resource.usage.dto.ResourceLoanQuery;
import com.bory.gad.resource.usage.dto.ResourceLoanReturnRequest;
import com.bory.gad.resource.usage.dto.ResourceLoanUpsertRequest;
import com.bory.gad.resource.usage.service.IResourceLoanService;
import org.springframework.security.access.prepost.PreAuthorize;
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
 * 办公资源借用接口（GAD-03 批次4D：gad_resource_loan / line）。
 *
 * <p>流程：DRAFT → SUBMITTED（仅借用人）→ BORROWED（借出确认人不得为借用人，资源回写 BORROWED）/ REJECTED；
 * BORROWED/PARTIAL_RETURN/OVERDUE 可归还验收（验收人不得为借用人，全部归还后 RETURNED 并回写资源 AVAILABLE）；
 * BORROWED/PARTIAL_RETURN 超期后可标记 OVERDUE；DRAFT/SUBMITTED 可取消。
 */
@RestController
@RequestMapping("/gad/resource/loan")
public class ResourceLoanController extends BaseController {

    private final IResourceLoanService loanService;

    public ResourceLoanController(IResourceLoanService loanService) {
        this.loanService = loanService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceLoanPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceLoanQuery query) {
        return getDataTable(loanService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceLoanPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(loanService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceLoanPermissions.ADD + "')")
    @Log(title = "办公资源借用新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceLoanUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(loanService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceLoanPermissions.EDIT + "')")
    @Log(title = "办公资源借用修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ResourceLoanUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        loanService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceLoanPermissions.SUBMIT + "')")
    @Log(title = "办公资源借用提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        loanService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceLoanPermissions.CONFIRM + "')")
    @Log(title = "办公资源借出确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        loanService.confirm(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceLoanPermissions.REJECT + "')")
    @Log(title = "办公资源借用驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceLoanActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        loanService.reject(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceLoanPermissions.RETURN + "')")
    @Log(title = "办公资源归还验收", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/return")
    public AjaxResult returnLoan(@PathVariable("id") Long id,
                                 @RequestParam(value = "companyId", required = false) Long companyId,
                                 @RequestBody(required = false) ResourceLoanReturnRequest request,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        loanService.returnLoan(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceLoanPermissions.OVERDUE + "')")
    @Log(title = "办公资源借用逾期标记", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/overdue")
    public AjaxResult overdue(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        loanService.overdue(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceLoanPermissions.CANCEL + "')")
    @Log(title = "办公资源借用取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceLoanActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        loanService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
