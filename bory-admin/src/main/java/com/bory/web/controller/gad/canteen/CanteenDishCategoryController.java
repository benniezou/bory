package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.base.constants.CanteenDishCategoryPermissions;
import com.bory.gad.canteen.base.dto.CanteenDishCategoryQuery;
import com.bory.gad.canteen.base.dto.CanteenDishCategoryUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.service.ICanteenDishCategoryService;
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
 * 菜品分类接口（GAD-07 批次7A）。
 *
 * <p>分类编码公司内唯一且不可修改；上级分类不允许选择自身或下级；写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/canteen/dish-category")
public class CanteenDishCategoryController extends BaseController {

    private final ICanteenDishCategoryService dishCategoryService;

    public CanteenDishCategoryController(ICanteenDishCategoryService dishCategoryService) {
        this.dishCategoryService = dishCategoryService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenDishCategoryPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenDishCategoryQuery query) {
        return getDataTable(dishCategoryService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenDishCategoryPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(dishCategoryService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenDishCategoryPermissions.ADD + "')")
    @Log(title = "菜品分类新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody CanteenDishCategoryUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(dishCategoryService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenDishCategoryPermissions.EDIT + "')")
    @Log(title = "菜品分类修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody CanteenDishCategoryUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        dishCategoryService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenDishCategoryPermissions.STATUS + "')")
    @Log(title = "菜品分类状态变更", businessType = BusinessType.UPDATE)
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
        dishCategoryService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
