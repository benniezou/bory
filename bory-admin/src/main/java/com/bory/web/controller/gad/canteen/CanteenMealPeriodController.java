package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.base.constants.CanteenMealPeriodPermissions;
import com.bory.gad.canteen.base.dto.CanteenMealPeriodQuery;
import com.bory.gad.canteen.base.dto.CanteenMealPeriodUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.service.ICanteenMealPeriodService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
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
 * 餐厅餐次定义接口（GAD-07 批次7A）。
 *
 * <p>餐次编码餐厅内唯一且不可修改；开始时间必须早于结束时间；写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/canteen/meal-period")
public class CanteenMealPeriodController extends BaseController {

    private final ICanteenMealPeriodService mealPeriodService;

    public CanteenMealPeriodController(ICanteenMealPeriodService mealPeriodService) {
        this.mealPeriodService = mealPeriodService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealPeriodPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenMealPeriodQuery query) {
        return getDataTable(mealPeriodService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealPeriodPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(mealPeriodService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealPeriodPermissions.ADD + "')")
    @Log(title = "餐厅餐次新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody CanteenMealPeriodUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(mealPeriodService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealPeriodPermissions.EDIT + "')")
    @Log(title = "餐厅餐次修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody CanteenMealPeriodUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        mealPeriodService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealPeriodPermissions.STATUS + "')")
    @Log(title = "餐厅餐次状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "targetStatus", required = false) String targetStatus,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) CanteenStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        CanteenStatusRequest statusRequest = request == null ? new CanteenStatusRequest() : request;
        if (StringUtils.hasText(targetStatus)) {
            statusRequest.setTargetStatus(targetStatus);
        }
        if (StringUtils.hasText(status)) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason)) {
            statusRequest.setReason(reason);
        }
        mealPeriodService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
