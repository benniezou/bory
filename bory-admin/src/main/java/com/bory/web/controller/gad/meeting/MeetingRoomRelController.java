package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.core.constants.MeetingRoomRelPermissions;
import com.bory.gad.meeting.core.dto.MeetingRoomRelQuery;
import com.bory.gad.meeting.core.dto.MeetingRoomRelUpsertRequest;
import com.bory.gad.meeting.core.service.IMeetingRoomRelService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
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
 * 会议会议室关联接口（GAD-04 批次5C：gad_meeting_room_rel）。
 *
 * <p>一场会议可关联多个会议室（MAIN/BRANCH/WAITING/OTHER）；仅在会议未取消/未完成时可维护；
 * 写入时按会议室加行锁并校验会议室同公司、开放且可用、布局归属、唯一键（会议+会议室+开始时间）
 * 以及跨关联/预约/安排占用冲突，并冗余会议室名称/位置/容量快照。
 */
@RestController
@RequestMapping("/gad/meeting/meeting-room-rel")
public class MeetingRoomRelController extends BaseController {

    private final IMeetingRoomRelService roomRelService;

    public MeetingRoomRelController(IMeetingRoomRelService roomRelService) {
        this.roomRelService = roomRelService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomRelPermissions.LIST + "')")
    @GetMapping("/list")
    public AjaxResult list(MeetingRoomRelQuery query) {
        return AjaxResult.success(roomRelService.list(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomRelPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(roomRelService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomRelPermissions.ADD + "')")
    @Log(title = "会议会议室关联新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingRoomRelUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(roomRelService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomRelPermissions.EDIT + "')")
    @Log(title = "会议会议室关联修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MeetingRoomRelUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        roomRelService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomRelPermissions.REMOVE + "')")
    @Log(title = "会议会议室关联移除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        roomRelService.remove(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }
}
