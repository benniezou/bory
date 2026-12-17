package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.run.constants.ReportQueryProfilePermissions;
import com.bory.gad.report.run.dto.ReportQueryProfileActionRequest;
import com.bory.gad.report.run.dto.ReportQueryProfileQuery;
import com.bory.gad.report.run.dto.ReportQueryProfileUpsertRequest;
import com.bory.gad.report.run.service.IReportQueryProfileService;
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

/** 用户报表查询方案接口（GAD-11 批次9B）：列表、详情、新增、修改、设默认、状态变更。 */
@RestController
@RequestMapping("/gad/report/query-profile")
public class ReportQueryProfileController extends BaseController {

    private final IReportQueryProfileService profileService;

    public ReportQueryProfileController(IReportQueryProfileService profileService) {
        this.profileService = profileService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportQueryProfilePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportQueryProfileQuery query) {
        return getDataTable(profileService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportQueryProfilePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(profileService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportQueryProfilePermissions.ADD + "')")
    @Log(title = "报表查询方案新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ReportQueryProfileUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(profileService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportQueryProfilePermissions.EDIT + "')")
    @Log(title = "报表查询方案修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ReportQueryProfileUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        profileService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportQueryProfilePermissions.DEFAULT + "')")
    @Log(title = "报表查询方案设默认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/default")
    public AjaxResult setDefault(@PathVariable("id") Long id,
                                 @RequestParam(value = "companyId", required = false) Long companyId,
                                 @RequestParam(value = "reason", required = false) String reason,
                                 @RequestBody(required = false)
                                 ReportQueryProfileActionRequest request,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        ReportQueryProfileActionRequest actionRequest = request == null
                ? new ReportQueryProfileActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        profileService.setDefault(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportQueryProfilePermissions.STATUS + "')")
    @Log(title = "报表查询方案状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false)
                                   ReportQueryProfileActionRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        ReportQueryProfileActionRequest actionRequest = request == null
                ? new ReportQueryProfileActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(status) && !StringUtils.hasText(actionRequest.getStatus())) {
            actionRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        profileService.changeStatus(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
