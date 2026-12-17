package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.base.constants.CanteenPermissions;
import com.bory.gad.canteen.base.dto.CanteenQuery;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.dto.CanteenUpsertRequest;
import com.bory.gad.canteen.base.service.ICanteenService;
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
 * 员工餐厅档案接口（GAD-07 批次7A）。
 *
 * <p>餐厅编码由用户录入、公司内唯一且修改时不可变更；状态 DRAFT/ACTIVE/SUSPENDED/CLOSED 按矩阵流转；
 * 所有写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/canteen/canteen")
public class CanteenController extends BaseController {

    private final ICanteenService canteenService;

    public CanteenController(ICanteenService canteenService) {
        this.canteenService = canteenService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenQuery query) {
        return getDataTable(canteenService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(canteenService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenPermissions.ADD + "')")
    @Log(title = "员工餐厅新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody CanteenUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(canteenService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenPermissions.EDIT + "')")
    @Log(title = "员工餐厅修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody CanteenUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        canteenService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenPermissions.STATUS + "')")
    @Log(title = "员工餐厅状态变更", businessType = BusinessType.UPDATE)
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
        canteenService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
