package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.room.constants.MeetingRoomOpeningPermissions;
import com.bory.gad.meeting.room.dto.MeetingRoomOpeningQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomOpeningUpsertRequest;
import com.bory.gad.meeting.room.service.IMeetingRoomOpeningService;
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
 * 会议室常规开放时段接口（GAD-04 批次5A）。
 *
 * <p>表无 company_id，按所属会议室公司隔离；星期 1-7；start_time &lt; end_time；
 * 同会议室同星期内时间与生效区间均重叠的时段不允许并存。
 */
@RestController
@RequestMapping("/gad/meeting/room-opening")
public class MeetingRoomOpeningController extends BaseController {

    private final IMeetingRoomOpeningService openingService;

    public MeetingRoomOpeningController(IMeetingRoomOpeningService openingService) {
        this.openingService = openingService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomOpeningPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingRoomOpeningQuery query) {
        return getDataTable(openingService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomOpeningPermissions.ADD + "')")
    @Log(title = "会议室开放时段新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingRoomOpeningUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(openingService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomOpeningPermissions.EDIT + "')")
    @Log(title = "会议室开放时段修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MeetingRoomOpeningUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        openingService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomOpeningPermissions.DELETE + "')")
    @Log(title = "会议室开放时段删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult delete(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        openingService.delete(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }
}
