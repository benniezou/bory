package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.base.constants.DormBedPermissions;
import com.bory.gad.dorm.base.dto.DormBedQuery;
import com.bory.gad.dorm.base.dto.DormBedStatusRequest;
import com.bory.gad.dorm.base.dto.DormBedUpsertRequest;
import com.bory.gad.dorm.base.service.IDormBedService;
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
 * 宿舍床位档案接口（GAD-06 批次6A）。
 *
 * <p>OCCUPIED/RESERVED 由入住业务维护，不允许人工设置/流转；所有写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/dorm/bed")
public class DormBedController extends BaseController {

    private final IDormBedService bedService;

    public DormBedController(IDormBedService bedService) {
        this.bedService = bedService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormBedPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormBedQuery query) {
        return getDataTable(bedService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormBedPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(bedService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormBedPermissions.ADD + "')")
    @Log(title = "宿舍床位新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormBedUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(bedService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormBedPermissions.EDIT + "')")
    @Log(title = "宿舍床位修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormBedUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        bedService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormBedPermissions.STATUS + "')")
    @Log(title = "宿舍床位状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "targetStatus", required = false) String targetStatus,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) DormBedStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        DormBedStatusRequest statusRequest = request == null ? new DormBedStatusRequest() : request;
        if (StringUtils.hasText(targetStatus)) {
            statusRequest.setTargetStatus(targetStatus);
        }
        if (StringUtils.hasText(status)) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason)) {
            statusRequest.setReason(reason);
        }
        bedService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
