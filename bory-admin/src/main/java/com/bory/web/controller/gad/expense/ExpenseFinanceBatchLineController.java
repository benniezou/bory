package com.bory.web.controller.gad.expense;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.gad.expense.finance.constants.ExpenseFinanceBatchLinePermissions;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchLineQuery;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchLineRequest;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchLineResultRequest;
import com.bory.gad.expense.finance.service.IExpenseFinanceBatchLineService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 财务交接批次明细接口（GAD-10 批次8C）：列表、详情、新增、移除、结果回写。 */
@RestController
@RequestMapping("/gad/expense/finance-batch-line")
public class ExpenseFinanceBatchLineController extends BaseController {

    private final IExpenseFinanceBatchLineService lineService;

    public ExpenseFinanceBatchLineController(IExpenseFinanceBatchLineService lineService) {
        this.lineService = lineService;
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseFinanceBatchLinePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExpenseFinanceBatchLineQuery query) {
        return getDataTable(lineService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseFinanceBatchLinePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(lineService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseFinanceBatchLinePermissions.ADD + "')")
    @Log(title = "财务交接明细新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult add(@RequestBody ExpenseFinanceBatchLineRequest request,
                          @RequestHeader(value = "Idempotency-Key", required = false)
                          String idempotencyKey) {
        return AjaxResult.success(lineService.add(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseFinanceBatchLinePermissions.REMOVE + "')")
    @Log(title = "财务交接明细移除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        lineService.remove(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseFinanceBatchLinePermissions.RESULT + "')")
    @Log(title = "财务交接明细结果回写", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/result")
    public AjaxResult result(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody ExpenseFinanceBatchLineResultRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        Long bodyCompanyId = request == null ? null : request.getCompanyId();
        if (companyId != null && bodyCompanyId != null && !companyId.equals(bodyCompanyId)) {
            throw new ServiceException("请求体公司ID与路径公司ID不一致");
        }
        Long resolvedCompanyId = companyId != null ? companyId : bodyCompanyId;
        return AjaxResult.success(lineService.markResult(resolvedCompanyId, id, request,
                idempotencyKey));
    }
}
