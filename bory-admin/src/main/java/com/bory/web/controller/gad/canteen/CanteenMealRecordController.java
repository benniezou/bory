package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.meal.constants.CanteenMealRecordPermissions;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordQuery;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordUpsertRequest;
import com.bory.gad.canteen.meal.service.ICanteenMealRecordService;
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
 * 员工就餐记录接口（GAD-07 批次7B）。
 *
 * <p>编号由系统生成；补贴金额按补贴标准计算不允许手工指定；外部来源须带外部流水号且不可重复；
 * 仅正常记录允许修改或作废；写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/canteen/meal-record")
public class CanteenMealRecordController extends BaseController {

    private final ICanteenMealRecordService mealRecordService;

    public CanteenMealRecordController(ICanteenMealRecordService mealRecordService) {
        this.mealRecordService = mealRecordService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealRecordPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenMealRecordQuery query) {
        return getDataTable(mealRecordService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealRecordPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(mealRecordService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealRecordPermissions.ADD + "')")
    @Log(title = "员工就餐记录新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody CanteenMealRecordUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(mealRecordService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealRecordPermissions.EDIT + "')")
    @Log(title = "员工就餐记录修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody CanteenMealRecordUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        mealRecordService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealRecordPermissions.VOID + "')")
    @Log(title = "员工就餐记录作废", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/void")
    public AjaxResult voidRecord(@PathVariable("id") Long id,
                                 @RequestParam("companyId") Long companyId,
                                 @RequestBody(required = false) CanteenActionRequest request,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        mealRecordService.voidRecord(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
