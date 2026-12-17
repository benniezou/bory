package com.bory.web.controller.gad.expense;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.expense.bill.constants.ExpenseBillLinePermissions;
import com.bory.gad.expense.bill.dto.ExpenseBillLineQuery;
import com.bory.gad.expense.bill.dto.ExpenseBillLineReplaceRequest;
import com.bory.gad.expense.bill.dto.ExpenseBillLineRequest;
import com.bory.gad.expense.bill.service.IExpenseBillLineService;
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

/** 行政费用明细接口（GAD-10 批次8A）：列表、详情、新增、修改、删除、整体替换（仅 DRAFT 费用单）。 */
@RestController
@RequestMapping("/gad/expense/bill-line")
public class ExpenseBillLineController extends BaseController {

    private final IExpenseBillLineService lineService;

    public ExpenseBillLineController(IExpenseBillLineService lineService) {
        this.lineService = lineService;
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillLinePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExpenseBillLineQuery query) {
        return getDataTable(lineService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillLinePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(lineService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillLinePermissions.ADD + "')")
    @Log(title = "行政费用明细新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult add(@RequestBody ExpenseBillLineRequest request,
                          @RequestHeader(value = "Idempotency-Key", required = false)
                          String idempotencyKey) {
        return AjaxResult.success(lineService.add(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillLinePermissions.EDIT + "')")
    @Log(title = "行政费用明细修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ExpenseBillLineRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        lineService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillLinePermissions.DELETE + "')")
    @Log(title = "行政费用明细删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult delete(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        lineService.delete(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ExpenseBillLinePermissions.REPLACE + "')")
    @Log(title = "行政费用明细整体替换", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/replace")
    public AjaxResult replace(@RequestBody ExpenseBillLineReplaceRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        return AjaxResult.success(lineService.replace(request, idempotencyKey));
    }
}
