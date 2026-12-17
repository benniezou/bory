package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.room.constants.MeetingRoomResourcePermissions;
import com.bory.gad.meeting.room.dto.MeetingRoomConfigStatusRequest;
import com.bory.gad.meeting.room.dto.MeetingRoomResourceQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomResourceUpsertRequest;
import com.bory.gad.meeting.room.service.IMeetingRoomResourceService;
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
 * 会议室关联办公资源接口（GAD-04 批次5A：资源配置 + 启停）。
 *
 * <p>company_id 落表隔离；同会议室同资源唯一；resource_role 枚举校验，数量大于 0（缺省 1）；
 * 生效区间 valid_from &lt;= valid_to；更新不允许调整所属会议室或资源。
 */
@RestController
@RequestMapping("/gad/meeting/room-resource")
public class MeetingRoomResourceController extends BaseController {

    private final IMeetingRoomResourceService resourceService;

    public MeetingRoomResourceController(IMeetingRoomResourceService resourceService) {
        this.resourceService = resourceService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomResourcePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingRoomResourceQuery query) {
        return getDataTable(resourceService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomResourcePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(resourceService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomResourcePermissions.ADD + "')")
    @Log(title = "会议室办公资源新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingRoomResourceUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(resourceService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomResourcePermissions.EDIT + "')")
    @Log(title = "会议室办公资源修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MeetingRoomResourceUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        resourceService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomResourcePermissions.STATUS + "')")
    @Log(title = "会议室办公资源状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestBody(required = false) MeetingRoomConfigStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        resourceService.changeStatus(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
