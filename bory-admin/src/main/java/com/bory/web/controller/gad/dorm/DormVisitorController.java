package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.daily.constants.DormVisitorPermissions;
import com.bory.gad.dorm.daily.dto.DormVisitorActionRequest;
import com.bory.gad.dorm.daily.dto.DormVisitorArriveRequest;
import com.bory.gad.dorm.daily.dto.DormVisitorLeaveRequest;
import com.bory.gad.dorm.daily.dto.DormVisitorQuery;
import com.bory.gad.dorm.daily.dto.DormVisitorUpsertRequest;
import com.bory.gad.dorm.daily.service.IDormVisitorService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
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
 * 宿舍访客登记接口（GAD-06 批次6E）：列表、详情、新增、修改、确认、拒绝、取消、到达、离开。
 */
@RestController
@RequestMapping("/gad/dorm/visitor")
public class DormVisitorController extends BaseController {

    private final IDormVisitorService visitorService;

    public DormVisitorController(IDormVisitorService visitorService) {
        this.visitorService = visitorService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormVisitorPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormVisitorQuery query) {
        return getDataTable(visitorService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormVisitorPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(visitorService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormVisitorPermissions.ADD + "')")
    @Log(title = "宿舍访客登记新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormVisitorUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(visitorService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormVisitorPermissions.EDIT + "')")
    @Log(title = "宿舍访客登记修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormVisitorUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        visitorService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormVisitorPermissions.CONFIRM + "')")
    @Log(title = "宿舍访客登记确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestParam(value = "reason", required = false) String reason,
                              @RequestBody(required = false) DormVisitorActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        DormVisitorActionRequest actionRequest = request == null
                ? new DormVisitorActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        visitorService.confirm(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormVisitorPermissions.REJECT + "')")
    @Log(title = "宿舍访客登记拒绝", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormVisitorActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormVisitorActionRequest actionRequest = request == null
                ? new DormVisitorActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        visitorService.reject(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormVisitorPermissions.CANCEL + "')")
    @Log(title = "宿舍访客登记取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormVisitorActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormVisitorActionRequest actionRequest = request == null
                ? new DormVisitorActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        visitorService.cancel(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormVisitorPermissions.ARRIVE + "')")
    @Log(title = "宿舍访客到达登记", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/arrive")
    public AjaxResult arrive(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormVisitorArriveRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormVisitorArriveRequest arriveRequest = request == null
                ? new DormVisitorArriveRequest() : request;
        if (companyId != null && arriveRequest.getCompanyId() == null) {
            arriveRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(arriveRequest.getReason())) {
            arriveRequest.setReason(reason);
        }
        visitorService.arrive(companyId, id, arriveRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormVisitorPermissions.LEAVE + "')")
    @Log(title = "宿舍访客离开登记", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/leave")
    public AjaxResult leave(@PathVariable("id") Long id,
                            @RequestParam(value = "companyId", required = false) Long companyId,
                            @RequestParam(value = "reason", required = false) String reason,
                            @RequestBody(required = false) DormVisitorLeaveRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        DormVisitorLeaveRequest leaveRequest = request == null
                ? new DormVisitorLeaveRequest() : request;
        if (companyId != null && leaveRequest.getCompanyId() == null) {
            leaveRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(leaveRequest.getReason())) {
            leaveRequest.setReason(reason);
        }
        visitorService.leave(companyId, id, leaveRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
