package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.room.constants.MeetingRoomPermissions;
import com.bory.gad.meeting.room.dto.MeetingRoomQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomStatusChangeRequest;
import com.bory.gad.meeting.room.dto.MeetingRoomUpsertRequest;
import com.bory.gad.meeting.room.service.IMeetingRoomService;
import org.springframework.security.access.prepost.PreAuthorize;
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
 * 会议室档案接口（GAD-04 批次5A：档案 + 版本历史 + 状态历史）。
 *
 * <p>会议室编码由编号规则 GAD_MEETING_ROOM（GAD-MR-xxxxxx）发号，创建时发放且不回收；
 * 修改/状态变更均推进 version_no 并写版本快照与状态历史；所有写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/meeting/room")
public class MeetingRoomController extends BaseController {

    private final IMeetingRoomService roomService;

    public MeetingRoomController(IMeetingRoomService roomService) {
        this.roomService = roomService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingRoomQuery query) {
        return getDataTable(roomService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(roomService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomPermissions.ADD + "')")
    @Log(title = "会议室档案新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingRoomUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(roomService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomPermissions.EDIT + "')")
    @Log(title = "会议室档案修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MeetingRoomUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        roomService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomPermissions.STATUS + "')")
    @Log(title = "会议室状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestBody(required = false) MeetingRoomStatusChangeRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        roomService.changeStatus(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomPermissions.VERSION + "')")
    @GetMapping("/{id}/versions")
    public AjaxResult versions(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(roomService.versions(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomPermissions.VERSION + "')")
    @GetMapping("/{id}/status-history")
    public AjaxResult statusHistory(@PathVariable("id") Long id,
                                    @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(roomService.statusHistory(companyId, id));
    }
}
