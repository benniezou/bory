package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.meal.constants.CanteenMealImportLinePermissions;
import com.bory.gad.canteen.meal.dto.CanteenMealImportLineQuery;
import com.bory.gad.canteen.meal.dto.CanteenMealImportLineUpsertRequest;
import com.bory.gad.canteen.meal.service.ICanteenMealImportLineService;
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
 * 员工就餐导入明细接口（GAD-07 批次7B）。
 *
 * <p>仅已上传批次允许维护明细；仅待预检明细允许修改；幂等键与批次行号唯一；写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/canteen/meal-import-line")
public class CanteenMealImportLineController extends BaseController {

    private final ICanteenMealImportLineService mealImportLineService;

    public CanteenMealImportLineController(ICanteenMealImportLineService mealImportLineService) {
        this.mealImportLineService = mealImportLineService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealImportLinePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenMealImportLineQuery query) {
        return getDataTable(mealImportLineService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealImportLinePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(mealImportLineService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealImportLinePermissions.ADD + "')")
    @Log(title = "员工就餐导入明细新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody CanteenMealImportLineUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(mealImportLineService.add(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealImportLinePermissions.EDIT + "')")
    @Log(title = "员工就餐导入明细修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody CanteenMealImportLineUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        mealImportLineService.update(request, idempotencyKey);
        return AjaxResult.success();
    }
}
