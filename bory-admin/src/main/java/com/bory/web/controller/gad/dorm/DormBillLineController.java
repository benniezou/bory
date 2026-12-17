package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.fee.constants.DormBillLinePermissions;
import com.bory.gad.dorm.fee.dto.DormBillLineQuery;
import com.bory.gad.dorm.fee.dto.DormBillLineReplaceRequest;
import com.bory.gad.dorm.fee.dto.DormBillLineRequest;
import com.bory.gad.dorm.fee.service.IDormBillLineService;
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

/**
 * 宿舍费用账单明细接口（GAD-06 批次6D）：列表（必传账单ID）、详情、新增、修改、删除、整单替换。
 */
@RestController
@RequestMapping("/gad/dorm/bill-line")
public class DormBillLineController extends BaseController {

    private final IDormBillLineService lineService;

    public DormBillLineController(IDormBillLineService lineService) {
        this.lineService = lineService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormBillLinePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormBillLineQuery query) {
        return getDataTable(lineService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormBillLinePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(lineService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormBillLinePermissions.ADD + "')")
    @Log(title = "宿舍费用账单明细新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult add(@RequestBody DormBillLineRequest request,
                          @RequestHeader(value = "Idempotency-Key", required = false)
                          String idempotencyKey) {
        return AjaxResult.success(lineService.add(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormBillLinePermissions.EDIT + "')")
    @Log(title = "宿舍费用账单明细修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormBillLineRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        lineService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormBillLinePermissions.DELETE + "')")
    @Log(title = "宿舍费用账单明细删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult delete(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        lineService.delete(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormBillLinePermissions.REPLACE + "')")
    @Log(title = "宿舍费用账单明细整体替换", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/replace")
    public AjaxResult replace(@RequestBody DormBillLineReplaceRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        return AjaxResult.success(lineService.replace(request, idempotencyKey));
    }
}
