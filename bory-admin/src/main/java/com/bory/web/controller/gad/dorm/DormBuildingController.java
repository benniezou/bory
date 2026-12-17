package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.base.constants.DormBuildingPermissions;
import com.bory.gad.dorm.base.dto.DormBuildingQuery;
import com.bory.gad.dorm.base.dto.DormBuildingStatusRequest;
import com.bory.gad.dorm.base.dto.DormBuildingUpsertRequest;
import com.bory.gad.dorm.base.service.IDormBuildingService;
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
 * 宿舍楼栋档案接口（GAD-06 批次6A）。
 *
 * <p>楼栋编码由用户录入、公司内唯一且修改时不可变更；状态 DRAFT/ACTIVE/SUSPENDED/CLOSED 按矩阵流转；
 * 所有写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/dorm/building")
public class DormBuildingController extends BaseController {

    private final IDormBuildingService buildingService;

    public DormBuildingController(IDormBuildingService buildingService) {
        this.buildingService = buildingService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormBuildingPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormBuildingQuery query) {
        return getDataTable(buildingService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormBuildingPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(buildingService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormBuildingPermissions.ADD + "')")
    @Log(title = "宿舍楼栋新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormBuildingUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(buildingService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormBuildingPermissions.EDIT + "')")
    @Log(title = "宿舍楼栋修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormBuildingUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        buildingService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormBuildingPermissions.STATUS + "')")
    @Log(title = "宿舍楼栋状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "targetStatus", required = false) String targetStatus,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) DormBuildingStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        DormBuildingStatusRequest statusRequest = request == null ? new DormBuildingStatusRequest() : request;
        if (StringUtils.hasText(targetStatus)) {
            statusRequest.setTargetStatus(targetStatus);
        }
        if (StringUtils.hasText(status)) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason)) {
            statusRequest.setReason(reason);
        }
        buildingService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
