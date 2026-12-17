package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.meal.constants.CanteenMealReversalPermissions;
import com.bory.gad.canteen.meal.dto.CanteenMealReversalCreateRequest;
import com.bory.gad.canteen.meal.dto.CanteenMealReversalQuery;
import com.bory.gad.canteen.meal.service.ICanteenMealReversalService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 员工就餐冲销记录接口（GAD-07 批次7B）。
 *
 * <p>仅正常状态就餐记录允许冲销；确认人不得为申请人或原记录制单人；冲销金额不超过原记录原始金额；
 * 写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/canteen/meal-reversal")
public class CanteenMealReversalController extends BaseController {

    private final ICanteenMealReversalService mealReversalService;

    public CanteenMealReversalController(ICanteenMealReversalService mealReversalService) {
        this.mealReversalService = mealReversalService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealReversalPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenMealReversalQuery query) {
        return getDataTable(mealReversalService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealReversalPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(mealReversalService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealReversalPermissions.ADD + "')")
    @Log(title = "员工就餐冲销新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody CanteenMealReversalCreateRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(mealReversalService.create(request, idempotencyKey));
    }
}
