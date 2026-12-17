package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.meal.constants.CanteenMealImportBatchPermissions;
import com.bory.gad.canteen.meal.dto.CanteenMealImportBatchCreateRequest;
import com.bory.gad.canteen.meal.dto.CanteenMealImportBatchQuery;
import com.bory.gad.canteen.meal.service.ICanteenMealImportBatchService;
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
 * 员工就餐导入批次接口（GAD-07 批次7B）。
 *
 * <p>新建固定为已上传；仅已上传允许预检与维护明细；预检通过后确认（确认人不得为上传人）；确认后执行导入；
 * 已上传或预检状态允许取消；写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/canteen/meal-import-batch")
public class CanteenMealImportBatchController extends BaseController {

    private final ICanteenMealImportBatchService mealImportBatchService;

    public CanteenMealImportBatchController(ICanteenMealImportBatchService mealImportBatchService) {
        this.mealImportBatchService = mealImportBatchService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealImportBatchPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenMealImportBatchQuery query) {
        return getDataTable(mealImportBatchService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealImportBatchPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(mealImportBatchService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealImportBatchPermissions.ADD + "')")
    @Log(title = "员工就餐导入批次新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody CanteenMealImportBatchCreateRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(mealImportBatchService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealImportBatchPermissions.PRECHECK + "')")
    @Log(title = "员工就餐导入批次预检", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/precheck")
    public AjaxResult precheck(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestBody(required = false) CanteenActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        mealImportBatchService.precheck(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealImportBatchPermissions.CONFIRM + "')")
    @Log(title = "员工就餐导入批次确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) CanteenActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        mealImportBatchService.confirm(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealImportBatchPermissions.PROCESS + "')")
    @Log(title = "员工就餐导入批次执行", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/process")
    public AjaxResult process(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) CanteenActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        mealImportBatchService.process(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenMealImportBatchPermissions.CANCEL + "')")
    @Log(title = "员工就餐导入批次取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) CanteenActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        mealImportBatchService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
