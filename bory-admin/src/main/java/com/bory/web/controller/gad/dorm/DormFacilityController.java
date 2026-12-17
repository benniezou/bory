package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.base.constants.DormFacilityPermissions;
import com.bory.gad.dorm.base.dto.DormFacilityQuery;
import com.bory.gad.dorm.base.dto.DormFacilityStatusRequest;
import com.bory.gad.dorm.base.dto.DormFacilityUpsertRequest;
import com.bory.gad.dorm.base.service.IDormFacilityService;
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
 * 宿舍设施档案接口（GAD-06 批次6A）。
 *
 * <p>设施编码由用户录入、公司内唯一；状态 NORMAL/FAULTY/MAINTENANCE 互转、三者可报废 RETIRED 终态；
 * 所有写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/dorm/facility")
public class DormFacilityController extends BaseController {

    private final IDormFacilityService facilityService;

    public DormFacilityController(IDormFacilityService facilityService) {
        this.facilityService = facilityService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormFacilityPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormFacilityQuery query) {
        return getDataTable(facilityService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormFacilityPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(facilityService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormFacilityPermissions.ADD + "')")
    @Log(title = "宿舍设施新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormFacilityUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(facilityService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormFacilityPermissions.EDIT + "')")
    @Log(title = "宿舍设施修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormFacilityUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        facilityService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormFacilityPermissions.STATUS + "')")
    @Log(title = "宿舍设施状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "targetStatus", required = false) String targetStatus,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) DormFacilityStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        DormFacilityStatusRequest statusRequest = request == null ? new DormFacilityStatusRequest() : request;
        if (StringUtils.hasText(targetStatus)) {
            statusRequest.setTargetStatus(targetStatus);
        }
        if (StringUtils.hasText(status)) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason)) {
            statusRequest.setReason(reason);
        }
        facilityService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
