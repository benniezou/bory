package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.room.constants.MeetingRoomCategoryPermissions;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryUpsertRequest;
import com.bory.gad.meeting.room.dto.MeetingRoomConfigStatusRequest;
import com.bory.gad.meeting.room.service.IMeetingRoomCategoryService;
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
 * 会议室分类接口（GAD-04 批次5A：分类树 + 启停）。
 *
 * <p>company_id 为空表示集团级分类，全租户可见且仅集团可维护；分类编码在同归属范围内唯一；
 * 父子同公司或挂接集团级分类，最多 5 级，禁止环；存在子分类时不允许调整上级。
 */
@RestController
@RequestMapping("/gad/meeting/room-category")
public class MeetingRoomCategoryController extends BaseController {

    private final IMeetingRoomCategoryService categoryService;

    public MeetingRoomCategoryController(IMeetingRoomCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomCategoryPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingRoomCategoryQuery query) {
        return getDataTable(categoryService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomCategoryPermissions.LIST + "')")
    @GetMapping("/tree")
    public AjaxResult tree(@RequestParam("companyId") Long companyId,
                           @RequestParam(value = "status", required = false) String status) {
        return AjaxResult.success(categoryService.tree(companyId, status));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomCategoryPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(categoryService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomCategoryPermissions.ADD + "')")
    @Log(title = "会议室分类新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingRoomCategoryUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(categoryService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomCategoryPermissions.EDIT + "')")
    @Log(title = "会议室分类修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MeetingRoomCategoryUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        categoryService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomCategoryPermissions.STATUS + "')")
    @Log(title = "会议室分类状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestBody(required = false) MeetingRoomConfigStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        categoryService.changeStatus(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
