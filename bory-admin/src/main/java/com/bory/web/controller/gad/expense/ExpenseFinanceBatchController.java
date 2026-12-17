package com.bory.web.controller.gad.expense;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.gad.expense.finance.constants.ExpenseFinanceBatchPermissions;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchActionRequest;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchQuery;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchRequest;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchResultRequest;
import com.bory.gad.expense.finance.service.IExpenseFinanceBatchService;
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

/** 财务交接批次接口（GAD-10 批次8C）：列表、详情、新增、修改、校验、发送/重试、结果回写、取消。 */
@RestController
@RequestMapping("/gad/expense/finance-batch")
public class ExpenseFinanceBatchController extends BaseController {

    private final IExpenseFinanceBatchService batchService;

    public ExpenseFinanceBatchController(IExpenseFinanceBatchService batchService) {
        this.batchService = batchService;
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseFinanceBatchPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExpenseFinanceBatchQuery query) {
        return getDataTable(batchService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseFinanceBatchPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(batchService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseFinanceBatchPermissions.ADD + "')")
    @Log(title = "财务交接批次新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ExpenseFinanceBatchRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(batchService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseFinanceBatchPermissions.EDIT + "')")
    @Log(title = "财务交接批次修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ExpenseFinanceBatchRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        batchService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseFinanceBatchPermissions.VALIDATE + "')")
    @Log(title = "财务交接批次校验", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/validate")
    public AjaxResult validate(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestParam(value = "reason", required = false) String reason,
                               @RequestBody(required = false) ExpenseFinanceBatchActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        ExpenseFinanceBatchActionRequest action = merge(companyId, reason, request);
        return AjaxResult.success(batchService.validate(action.getCompanyId(), id,
                action.getReason(), idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseFinanceBatchPermissions.SEND + "')")
    @Log(title = "财务交接批次发送", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/send")
    public AjaxResult send(@PathVariable("id") Long id,
                           @RequestParam(value = "companyId", required = false) Long companyId,
                           @RequestParam(value = "reason", required = false) String reason,
                           @RequestBody(required = false) ExpenseFinanceBatchActionRequest request,
                           @RequestHeader(value = "Idempotency-Key", required = false)
                           String idempotencyKey) {
        ExpenseFinanceBatchActionRequest action = merge(companyId, reason, request);
        return AjaxResult.success(batchService.send(action.getCompanyId(), id,
                action.getReason(), idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseFinanceBatchPermissions.RESULT + "')")
    @Log(title = "财务交接批次结果回写", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/result")
    public AjaxResult result(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody ExpenseFinanceBatchResultRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        Long resolvedCompanyId = mergeCompany(companyId,
                request == null ? null : request.getCompanyId());
        return AjaxResult.success(batchService.markResult(resolvedCompanyId, id, request,
                idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseFinanceBatchPermissions.CANCEL + "')")
    @Log(title = "财务交接批次取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) ExpenseFinanceBatchActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        ExpenseFinanceBatchActionRequest action = merge(companyId, reason, request);
        return AjaxResult.success(batchService.cancel(action.getCompanyId(), id,
                action.getReason(), idempotencyKey));
    }

    private Long mergeCompany(Long queryCompanyId, Long bodyCompanyId) {
        if (queryCompanyId != null && bodyCompanyId != null
                && !queryCompanyId.equals(bodyCompanyId)) {
            throw new ServiceException("请求体公司ID与路径公司ID不一致");
        }
        return queryCompanyId != null ? queryCompanyId : bodyCompanyId;
    }

    private ExpenseFinanceBatchActionRequest merge(Long companyId, String reason,
                                                   ExpenseFinanceBatchActionRequest request) {
        ExpenseFinanceBatchActionRequest action = request == null
                ? new ExpenseFinanceBatchActionRequest() : request;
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
