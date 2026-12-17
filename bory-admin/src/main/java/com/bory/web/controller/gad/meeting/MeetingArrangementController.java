package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.booking.constants.MeetingArrangementPermissions;
import com.bory.gad.meeting.booking.dto.MeetingArrangementActionRequest;
import com.bory.gad.meeting.booking.dto.MeetingArrangementQuery;
import com.bory.gad.meeting.booking.dto.MeetingArrangementUpsertRequest;
import com.bory.gad.meeting.booking.service.IMeetingArrangementService;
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
 * 会议安排接口（GAD-04 批次5B：会议安排 + 安排会议室明细）。
 *
 * <p>安排单号由编号规则 GAD_MEETING_ARRANGEMENT（GAD-MARxxxxxx）发放且拒绝手工指定；
 * 仅 PENDING 可编辑/确认/驳回；确认时在事务内按会议室升序加锁并重跑时间冲突检查，
 * 回写来源预约 CONFIRMED / 来源申请 ARRANGED；确认人/驳回人不得为安排人或申请人。
 */
@RestController
@RequestMapping("/gad/meeting/arrangement")
public class MeetingArrangementController extends BaseController {

    private final IMeetingArrangementService arrangementService;

    public MeetingArrangementController(IMeetingArrangementService arrangementService) {
        this.arrangementService = arrangementService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingArrangementPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingArrangementQuery query) {
        return getDataTable(arrangementService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingArrangementPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(arrangementService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingArrangementPermissions.ADD + "')")
    @Log(title = "会议安排新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingArrangementUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(arrangementService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingArrangementPermissions.EDIT + "')")
    @Log(title = "会议安排修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MeetingArrangementUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        arrangementService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingArrangementPermissions.CONFIRM + "')")
    @Log(title = "会议安排确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) MeetingArrangementActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        arrangementService.confirm(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingArrangementPermissions.REJECT + "')")
    @Log(title = "会议安排驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingArrangementActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        arrangementService.reject(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
