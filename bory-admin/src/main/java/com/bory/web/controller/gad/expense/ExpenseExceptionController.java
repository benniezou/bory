package com.bory.web.controller.gad.expense;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.gad.expense.finance.constants.ExpenseExceptionPermissions;
import com.bory.gad.expense.finance.dto.ExpenseExceptionActionRequest;
import com.bory.gad.expense.finance.dto.ExpenseExceptionQuery;
import com.bory.gad.expense.finance.dto.ExpenseExceptionRequest;
import com.bory.gad.expense.finance.dto.ExpenseExceptionResolveRequest;
import com.bory.gad.expense.finance.service.IExpenseExceptionService;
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

/** 行政费用异常记录接口（GAD-10 批次8C）：列表、详情、新增、开始处理、解决/忽略、关闭。 */
@RestController
@RequestMapping("/gad/expense/exception")
public class ExpenseExceptionController extends BaseController {

    private final IExpenseExceptionService exceptionService;

    public ExpenseExceptionController(IExpenseExceptionService exceptionService) {
        this.exceptionService = exceptionService;
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseExceptionPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExpenseExceptionQuery query) {
        return getDataTable(exceptionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseExceptionPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(exceptionService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseExceptionPermissions.ADD + "')")
    @Log(title = "行政费用异常记录新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ExpenseExceptionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(exceptionService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseExceptionPermissions.HANDLE + "')")
    @Log(title = "行政费用异常开始处理", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/handle")
    public AjaxResult handle(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) ExpenseExceptionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        ExpenseExceptionActionRequest action = merge(companyId, reason, request);
        return AjaxResult.success(exceptionService.handle(action.getCompanyId(), id,
                action.getAssignedEmployeeId(), action.getReason(), idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseExceptionPermissions.RESOLVE + "')")
    @Log(title = "行政费用异常解决", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/resolve")
    public AjaxResult resolve(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody ExpenseExceptionResolveRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        Long bodyCompanyId = request == null ? null : request.getCompanyId();
        if (companyId != null && bodyCompanyId != null && !companyId.equals(bodyCompanyId)) {
            throw new ServiceException("请求体公司ID与路径公司ID不一致");
        }
        Long resolvedCompanyId = companyId != null ? companyId : bodyCompanyId;
        return AjaxResult.success(exceptionService.resolve(resolvedCompanyId, id, request,
                idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseExceptionPermissions.CLOSE + "')")
    @Log(title = "行政费用异常关闭", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/close")
    public AjaxResult close(@PathVariable("id") Long id,
                            @RequestParam(value = "companyId", required = false) Long companyId,
                            @RequestParam(value = "reason", required = false) String reason,
                            @RequestBody(required = false) ExpenseExceptionActionRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        ExpenseExceptionActionRequest action = merge(companyId, reason, request);
        return AjaxResult.success(exceptionService.close(action.getCompanyId(), id,
                action.getReason(), idempotencyKey));
    }

    private ExpenseExceptionActionRequest merge(Long companyId, String reason,
                                                ExpenseExceptionActionRequest request) {
        ExpenseExceptionActionRequest action = request == null
                ? new ExpenseExceptionActionRequest() : request;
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
