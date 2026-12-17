package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.meal.constants.CanteenMealRecordLinePermissions;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordLineQuery;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordLineReplaceRequest;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordLineRequest;
import com.bory.gad.canteen.meal.service.ICanteenMealRecordLineService;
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
 * 就餐记录菜品明细接口（GAD-07 批次7B）。
 *
 * <p>仅正常状态就餐记录允许维护明细；同记录明细行号唯一；明细金额合计须与主记录一致；写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/canteen/meal-record-line")
public class CanteenMealRecordLineController extends BaseController {

    private final ICanteenMealRecordLineService mealRecordLineService;

    public CanteenMealRecordLineController(ICanteenMealRecordLineService mealRecordLineService) {
        this.mealRecordLineService = mealRecordLineService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealRecordLinePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenMealRecordLineQuery query) {
        return getDataTable(mealRecordLineService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealRecordLinePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(mealRecordLineService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealRecordLinePermissions.ADD + "')")
    @Log(title = "就餐记录菜品明细新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult add(@RequestParam("companyId") Long companyId,
                          @RequestParam("mealRecordId") Long mealRecordId,
                          @RequestBody CanteenMealRecordLineRequest request,
                          @RequestHeader(value = "Idempotency-Key", required = false)
                          String idempotencyKey) {
        return AjaxResult.success(mealRecordLineService.add(companyId, mealRecordId, request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealRecordLinePermissions.EDIT + "')")
    @Log(title = "就餐记录菜品明细修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody CanteenMealRecordLineRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        mealRecordLineService.update(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealRecordLinePermissions.REPLACE + "')")
    @Log(title = "就餐记录菜品明细整体替换", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/replace")
    public AjaxResult replace(@RequestBody CanteenMealRecordLineReplaceRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        return AjaxResult.success(mealRecordLineService.replace(request, idempotencyKey));
    }
}
