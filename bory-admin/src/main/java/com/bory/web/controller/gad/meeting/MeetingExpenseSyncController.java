package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.minutes.constants.MeetingExpenseSyncPermissions;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncFailRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncLogQuery;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncReverseRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncSuccessRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncTriggerRequest;
import com.bory.gad.meeting.minutes.service.IMeetingExpenseSyncService;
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
 * 会议费用归集交接接口（GAD-04 批次5E：gad_meeting_expense_sync_log，05.7 #8）。
 *
 * <p>GAD-10 尚未落地，仅提供幂等交接协议：发起归集（sync_key=GAD-MEETING-EXPENSE-{expenseId}，同公司唯一，
 * 重复发起复用 PENDING/FAILED 记录重试）、成功/失败回写、冲销（仅 SUCCESS/SYNCED → REVERSED）与只读对账。
 */
@RestController
@RequestMapping("/gad/meeting/expense-sync")
public class MeetingExpenseSyncController extends BaseController {

    private final IMeetingExpenseSyncService meetingExpenseSyncService;

    public MeetingExpenseSyncController(IMeetingExpenseSyncService meetingExpenseSyncService) {
        this.meetingExpenseSyncService = meetingExpenseSyncService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExpenseSyncPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingExpenseSyncLogQuery query) {
        return getDataTable(meetingExpenseSyncService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExpenseSyncPermissions.CHECK + "')")
    @GetMapping("/check")
    public AjaxResult check(@RequestParam(value = "companyId", required = false) Long companyId,
                            @RequestParam(value = "expenseId", required = false) Long expenseId) {
        return AjaxResult.success(meetingExpenseSyncService.check(companyId, expenseId));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExpenseSyncPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(meetingExpenseSyncService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExpenseSyncPermissions.TRIGGER + "')")
    @Log(title = "会议费用归集发起", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/trigger")
    public AjaxResult trigger(@RequestBody MeetingExpenseSyncTriggerRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        return AjaxResult.success(meetingExpenseSyncService.trigger(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExpenseSyncPermissions.RETRY + "')")
    @Log(title = "会议费用归集重试", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/retry")
    public AjaxResult retry(@PathVariable("id") Long id,
                            @RequestParam(value = "companyId", required = false) Long companyId,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        meetingExpenseSyncService.retry(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExpenseSyncPermissions.SUCCESS + "')")
    @Log(title = "会议费用归集成功回写", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/success")
    public AjaxResult markSuccess(@PathVariable("id") Long id,
                                  @RequestParam(value = "companyId", required = false) Long companyId,
                                  @RequestBody(required = false) MeetingExpenseSyncSuccessRequest request,
                                  @RequestHeader(value = "Idempotency-Key", required = false)
                                  String idempotencyKey) {
        meetingExpenseSyncService.markSuccess(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExpenseSyncPermissions.FAIL + "')")
    @Log(title = "会议费用归集失败回写", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/fail")
    public AjaxResult markFailed(@PathVariable("id") Long id,
                                 @RequestParam(value = "companyId", required = false) Long companyId,
                                 @RequestBody(required = false) MeetingExpenseSyncFailRequest request,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        meetingExpenseSyncService.markFailed(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExpenseSyncPermissions.REVERSE + "')")
    @Log(title = "会议费用归集冲销", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reverse")
    public AjaxResult reverse(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) MeetingExpenseSyncReverseRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        meetingExpenseSyncService.reverse(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
