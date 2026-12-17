package com.bory.web.controller.gad.expense;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.expense.finance.constants.ExpenseFilePermissions;
import com.bory.gad.expense.finance.dto.ExpenseFileBindRequest;
import com.bory.gad.expense.finance.dto.ExpenseFileQuery;
import com.bory.gad.expense.finance.service.IExpenseFileService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 行政费用附件关联接口（GAD-10 批次8C）：列表、详情、绑定、解绑。 */
@RestController
@RequestMapping("/gad/expense/file")
public class ExpenseFileController extends BaseController {

    private final IExpenseFileService fileService;

    public ExpenseFileController(IExpenseFileService fileService) {
        this.fileService = fileService;
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseFilePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExpenseFileQuery query) {
        return getDataTable(fileService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseFilePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(fileService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseFilePermissions.BIND + "')")
    @Log(title = "费用附件关联绑定", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult bind(@RequestBody ExpenseFileBindRequest request,
                           @RequestHeader(value = "Idempotency-Key", required = false)
                           String idempotencyKey) {
        return AjaxResult.success(fileService.bind(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseFilePermissions.UNBIND + "')")
    @Log(title = "费用附件关联解绑", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/unbind")
    public AjaxResult unbind(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(fileService.unbind(companyId, id, reason, idempotencyKey));
    }
}
