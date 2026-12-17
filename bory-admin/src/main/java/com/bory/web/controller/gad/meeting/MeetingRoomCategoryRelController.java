package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.room.constants.MeetingRoomCategoryRelPermissions;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryRelQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryRelRequest;
import com.bory.gad.meeting.room.service.IMeetingRoomCategoryRelService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 会议室分类关联接口（GAD-04 批次5A：会议室与分类绑定/解绑）。
 *
 * <p>关联表无 company_id，读写按所属会议室公司校验；停用分类不允许绑定；同会议室同分类唯一。
 */
@RestController
@RequestMapping("/gad/meeting/room-category-rel")
public class MeetingRoomCategoryRelController extends BaseController {

    private final IMeetingRoomCategoryRelService categoryRelService;

    public MeetingRoomCategoryRelController(IMeetingRoomCategoryRelService categoryRelService) {
        this.categoryRelService = categoryRelService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomCategoryRelPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingRoomCategoryRelQuery query) {
        return getDataTable(categoryRelService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomCategoryRelPermissions.ADD + "')")
    @Log(title = "会议室分类绑定", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult bind(@RequestBody MeetingRoomCategoryRelRequest request,
                           @RequestHeader(value = "Idempotency-Key", required = false)
                           String idempotencyKey) {
        return AjaxResult.success(categoryRelService.bind(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomCategoryRelPermissions.REMOVE + "')")
    @Log(title = "会议室分类解绑", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping
    public AjaxResult unbind(@RequestParam("companyId") Long companyId,
                             @RequestParam("roomId") Long roomId,
                             @RequestParam("categoryId") Long categoryId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        categoryRelService.unbind(companyId, roomId, categoryId, idempotencyKey);
        return AjaxResult.success();
    }
}
