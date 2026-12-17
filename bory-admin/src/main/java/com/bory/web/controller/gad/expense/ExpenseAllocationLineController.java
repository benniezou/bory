package com.bory.web.controller.gad.expense;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.expense.allocation.constants.ExpenseAllocationLinePermissions;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationLineQuery;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationLineReplaceRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationLineRequest;
import com.bory.gad.expense.allocation.service.IExpenseAllocationLineService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 费用分摊明细接口（GAD-10 批次8B）：列表、详情、新增、修改、删除、整体替换（仅 DRAFT 分摊单）。 */
@RestController
@RequestMapping("/gad/expense/allocation-line")
public class ExpenseAllocationLineController extends BaseController {

    private final IExpenseAllocationLineService lineService;

    public ExpenseAllocationLineController(IExpenseAllocationLineService lineService) {
        this.lineService = lineService;
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationLinePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExpenseAllocationLineQuery query) {
        return getDataTable(lineService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationLinePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(lineService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationLinePermissions.ADD + "')")
    @Log(title = "费用分摊明细新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult add(@RequestBody ExpenseAllocationLineRequest request,
                          @RequestHeader(value = "Idempotency-Key", required = false)
                          String idempotencyKey) {
        return AjaxResult.success(lineService.add(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationLinePermissions.EDIT + "')")
    @Log(title = "费用分摊明细修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ExpenseAllocationLineRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        lineService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationLinePermissions.DELETE + "')")
    @Log(title = "费用分摊明细删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult delete(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        lineService.delete(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseAllocationLinePermissions.REPLACE + "')")
    @Log(title = "费用分摊明细整体替换", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/replace")
    public AjaxResult replace(@RequestBody ExpenseAllocationLineReplaceRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        return AjaxResult.success(lineService.replace(request, idempotencyKey));
    }
}
