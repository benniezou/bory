package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.core.constants.MeetingNotificationPermissions;
import com.bory.gad.meeting.core.dto.MeetingNotificationActionRequest;
import com.bory.gad.meeting.core.dto.MeetingNotificationCreateRequest;
import com.bory.gad.meeting.core.dto.MeetingNotificationQuery;
import com.bory.gad.meeting.core.service.IMeetingNotificationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 会议通知记录接口（GAD-04 批次5C：gad_meeting_notification）。
 *
 * <p>仅做通知建档与发送状态维护（PENDING → SENT/FAILED/CANCELLED），不执行真实发送；
 * 标记失败必填失败原因，取消仅允许 PENDING。
 */
@RestController
@RequestMapping("/gad/meeting/notification")
public class MeetingNotificationController extends BaseController {

    private final IMeetingNotificationService notificationService;

    public MeetingNotificationController(IMeetingNotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingNotificationPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingNotificationQuery query) {
        return getDataTable(notificationService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingNotificationPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(notificationService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingNotificationPermissions.ADD + "')")
    @Log(title = "会议通知新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingNotificationCreateRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(notificationService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingNotificationPermissions.SEND + "')")
    @Log(title = "会议通知标记已发送", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/send")
    public AjaxResult markSent(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestBody(required = false) MeetingNotificationActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        notificationService.markSent(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingNotificationPermissions.FAIL + "')")
    @Log(title = "会议通知标记失败", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/fail")
    public AjaxResult markFailed(@PathVariable("id") Long id,
                                 @RequestParam(value = "companyId", required = false) Long companyId,
                                 @RequestBody(required = false) MeetingNotificationActionRequest request,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        notificationService.markFailed(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingNotificationPermissions.CANCEL + "')")
    @Log(title = "会议通知取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingNotificationActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        notificationService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
