package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.room.constants.MeetingRoomLayoutPermissions;
import com.bory.gad.meeting.room.dto.MeetingRoomConfigStatusRequest;
import com.bory.gad.meeting.room.dto.MeetingRoomLayoutQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomLayoutUpsertRequest;
import com.bory.gad.meeting.room.service.IMeetingRoomLayoutService;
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
 * 会议室座位布局接口（GAD-04 批次5A：布局配置 + 启停）。
 *
 * <p>布局表无 company_id，按所属会议室公司隔离；同会议室布局编码唯一；默认布局互斥；
 * layout_type 枚举校验，layout_config 需为合法 JSON。
 */
@RestController
@RequestMapping("/gad/meeting/room-layout")
public class MeetingRoomLayoutController extends BaseController {

    private final IMeetingRoomLayoutService layoutService;

    public MeetingRoomLayoutController(IMeetingRoomLayoutService layoutService) {
        this.layoutService = layoutService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomLayoutPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingRoomLayoutQuery query) {
        return getDataTable(layoutService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomLayoutPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(layoutService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomLayoutPermissions.ADD + "')")
    @Log(title = "会议室座位布局新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingRoomLayoutUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(layoutService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomLayoutPermissions.EDIT + "')")
    @Log(title = "会议室座位布局修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MeetingRoomLayoutUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        layoutService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomLayoutPermissions.STATUS + "')")
    @Log(title = "会议室座位布局状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestBody(required = false) MeetingRoomConfigStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        layoutService.changeStatus(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
