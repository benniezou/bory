package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.base.constants.DormFloorPermissions;
import com.bory.gad.dorm.base.dto.DormFloorQuery;
import com.bory.gad.dorm.base.dto.DormFloorStatusRequest;
import com.bory.gad.dorm.base.dto.DormFloorUpsertRequest;
import com.bory.gad.dorm.base.service.IDormFloorService;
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
 * 宿舍楼层档案接口（GAD-06 批次6A）。
 *
 * <p>楼层表无 company_id，读写均按所属楼栋做公司隔离；楼栋内编码与楼层序号唯一；所有写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/dorm/floor")
public class DormFloorController extends BaseController {

    private final IDormFloorService floorService;

    public DormFloorController(IDormFloorService floorService) {
        this.floorService = floorService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormFloorPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormFloorQuery query) {
        return getDataTable(floorService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormFloorPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(floorService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormFloorPermissions.ADD + "')")
    @Log(title = "宿舍楼层新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormFloorUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(floorService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormFloorPermissions.EDIT + "')")
    @Log(title = "宿舍楼层修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormFloorUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        floorService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormFloorPermissions.STATUS + "')")
    @Log(title = "宿舍楼层状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "targetStatus", required = false) String targetStatus,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) DormFloorStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        DormFloorStatusRequest statusRequest = request == null ? new DormFloorStatusRequest() : request;
        if (StringUtils.hasText(targetStatus)) {
            statusRequest.setTargetStatus(targetStatus);
        }
        if (StringUtils.hasText(status)) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason)) {
            statusRequest.setReason(reason);
        }
        floorService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
