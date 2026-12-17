package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.base.constants.DormRoomPermissions;
import com.bory.gad.dorm.base.dto.DormRoomQuery;
import com.bory.gad.dorm.base.dto.DormRoomStatusRequest;
import com.bory.gad.dorm.base.dto.DormRoomUpsertRequest;
import com.bory.gad.dorm.base.service.IDormRoomService;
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
 * 宿舍房间档案接口（GAD-06 批次6A）。
 *
 * <p>current_occupancy 由入住业务维护、新增固定 0 且修改不接收；FULL 状态由入住业务自动维护，不允许人工流转；
 * 所有写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/dorm/room")
public class DormRoomController extends BaseController {

    private final IDormRoomService roomService;

    public DormRoomController(IDormRoomService roomService) {
        this.roomService = roomService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormRoomPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormRoomQuery query) {
        return getDataTable(roomService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormRoomPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(roomService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormRoomPermissions.ADD + "')")
    @Log(title = "宿舍房间新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormRoomUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(roomService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormRoomPermissions.EDIT + "')")
    @Log(title = "宿舍房间修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormRoomUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        roomService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormRoomPermissions.STATUS + "')")
    @Log(title = "宿舍房间状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "targetStatus", required = false) String targetStatus,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) DormRoomStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        DormRoomStatusRequest statusRequest = request == null ? new DormRoomStatusRequest() : request;
        if (StringUtils.hasText(targetStatus)) {
            statusRequest.setTargetStatus(targetStatus);
        }
        if (StringUtils.hasText(status)) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason)) {
            statusRequest.setReason(reason);
        }
        roomService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
