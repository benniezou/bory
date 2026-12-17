package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.minutes.constants.MeetingExpensePermissions;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseActionRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseLinesRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseQuery;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseUpsertRequest;
import com.bory.gad.meeting.minutes.service.IMeetingExpenseService;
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
 * 会议费用登记接口（GAD-04 批次5E：gad_meeting_expense + gad_meeting_expense_line）。
 *
 * <p>费用登记编号由编号规则 GAD_MEETING_EXPENSE（GAD-MExxxxxx）自动发放，拒绝手工指定；
 * 状态机：DRAFT →(submit) SUBMITTED →(confirm，确认人不得为登记人) CONFIRMED / →(reject，必填原因) REJECTED；
 * DRAFT/REJECTED 可编辑主档与整单替换明细；DRAFT/SUBMITTED/REJECTED →(cancel，必填原因) CANCELLED；
 * 已归集（SYNCED）/已冲销（REVERSED）的费用禁止编辑与流转。
 */
@RestController
@RequestMapping("/gad/meeting/expense")
public class MeetingExpenseController extends BaseController {

    private final IMeetingExpenseService meetingExpenseService;

    public MeetingExpenseController(IMeetingExpenseService meetingExpenseService) {
        this.meetingExpenseService = meetingExpenseService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExpensePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingExpenseQuery query) {
        return getDataTable(meetingExpenseService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExpensePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(meetingExpenseService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExpensePermissions.ADD + "')")
    @Log(title = "会议费用登记新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingExpenseUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(meetingExpenseService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExpensePermissions.EDIT + "')")
    @Log(title = "会议费用登记修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MeetingExpenseUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingExpenseService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExpensePermissions.LINE + "')")
    @Log(title = "会议费用明细维护", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/lines")
    public AjaxResult replaceLines(@PathVariable("id") Long id,
                                   @RequestBody MeetingExpenseLinesRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        meetingExpenseService.replaceLines(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExpensePermissions.SUBMIT + "')")
    @Log(title = "会议费用登记提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingExpenseService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExpensePermissions.CONFIRM + "')")
    @Log(title = "会议费用登记确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) MeetingExpenseActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        meetingExpenseService.confirm(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExpensePermissions.REJECT + "')")
    @Log(title = "会议费用登记驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingExpenseActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingExpenseService.reject(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExpensePermissions.CANCEL + "')")
    @Log(title = "会议费用登记取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingExpenseActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingExpenseService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
