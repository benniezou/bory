package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.booking.constants.MeetingBookingPermissions;
import com.bory.gad.meeting.booking.dto.MeetingBookingActionRequest;
import com.bory.gad.meeting.booking.dto.MeetingBookingQuery;
import com.bory.gad.meeting.booking.dto.MeetingBookingReviewRequest;
import com.bory.gad.meeting.booking.dto.MeetingBookingUpsertRequest;
import com.bory.gad.meeting.booking.service.IMeetingBookingService;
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
 * 会议预约接口（GAD-04 批次5B：会议预约 + 预约会议室明细）。
 *
 * <p>预约单号由编号规则 GAD_MEETING_BOOKING（GAD-MBxxxxxx）发放且拒绝手工指定；
 * 仅 DRAFT 可编辑；提交与审核通过时在事务内按会议室升序加锁并重跑时间冲突检查；
 * 所有写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/meeting/booking")
public class MeetingBookingController extends BaseController {

    private final IMeetingBookingService bookingService;

    public MeetingBookingController(IMeetingBookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingBookingPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingBookingQuery query) {
        return getDataTable(bookingService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingBookingPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(bookingService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingBookingPermissions.ADD + "')")
    @Log(title = "会议预约新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingBookingUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(bookingService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingBookingPermissions.EDIT + "')")
    @Log(title = "会议预约修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MeetingBookingUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        bookingService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingBookingPermissions.SUBMIT + "')")
    @Log(title = "会议预约提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        bookingService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingBookingPermissions.REVIEW + "')")
    @Log(title = "会议预约审核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/review")
    public AjaxResult review(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody MeetingBookingReviewRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        bookingService.review(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingBookingPermissions.CANCEL + "')")
    @Log(title = "会议预约取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingBookingActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        bookingService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingBookingPermissions.COMPLETE + "')")
    @Log(title = "会议预约完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestBody(required = false) MeetingBookingActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        bookingService.complete(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
