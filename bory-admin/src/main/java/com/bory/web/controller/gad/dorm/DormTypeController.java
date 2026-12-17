package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.base.constants.DormTypePermissions;
import com.bory.gad.dorm.base.dto.DormTypeQuery;
import com.bory.gad.dorm.base.dto.DormTypeStatusRequest;
import com.bory.gad.dorm.base.dto.DormTypeUpsertRequest;
import com.bory.gad.dorm.base.service.IDormTypeService;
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
 * 宿舍类型档案接口（GAD-06 批次6A）。
 *
 * <p>类型编码由用户录入、公司内唯一；状态仅支持 ACTIVE/INACTIVE 互转；所有写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/dorm/type")
public class DormTypeController extends BaseController {

    private final IDormTypeService typeService;

    public DormTypeController(IDormTypeService typeService) {
        this.typeService = typeService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormTypePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormTypeQuery query) {
        return getDataTable(typeService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormTypePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(typeService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormTypePermissions.ADD + "')")
    @Log(title = "宿舍类型新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormTypeUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(typeService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormTypePermissions.EDIT + "')")
    @Log(title = "宿舍类型修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormTypeUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        typeService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormTypePermissions.STATUS + "')")
    @Log(title = "宿舍类型状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "targetStatus", required = false) String targetStatus,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) DormTypeStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        DormTypeStatusRequest statusRequest = request == null ? new DormTypeStatusRequest() : request;
        if (StringUtils.hasText(targetStatus)) {
            statusRequest.setTargetStatus(targetStatus);
        }
        if (StringUtils.hasText(status)) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason)) {
            statusRequest.setReason(reason);
        }
        typeService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
