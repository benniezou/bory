package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.governance.constants.ReportPermissionPermissions;
import com.bory.gad.report.governance.dto.ReportPermissionGrantRequest;
import com.bory.gad.report.governance.dto.ReportPermissionQuery;
import com.bory.gad.report.governance.dto.ReportPermissionRevokeRequest;
import com.bory.gad.report.governance.service.IReportPermissionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 报表访问授权接口（GAD-11 批次9C）：列表、详情、授予、撤销（无物理删除）。 */
@RestController
@RequestMapping("/gad/report/permission")
public class ReportPermissionController extends BaseController {

    private final IReportPermissionService permissionService;

    public ReportPermissionController(IReportPermissionService permissionService) {
        this.permissionService = permissionService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportPermissionPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportPermissionQuery query) {
        return getDataTable(permissionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportPermissionPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(permissionService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportPermissionPermissions.GRANT + "')")
    @Log(title = "报表访问授权授予", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult grant(@RequestBody ReportPermissionGrantRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        return AjaxResult.success(permissionService.grant(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportPermissionPermissions.REVOKE + "')")
    @Log(title = "报表访问授权撤销", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/revoke")
    public AjaxResult revoke(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) ReportPermissionRevokeRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        permissionService.revoke(id, mergeRevoke(companyId, reason, request), idempotencyKey);
        return AjaxResult.success();
    }

    private static ReportPermissionRevokeRequest mergeRevoke(
            Long companyId, String reason, ReportPermissionRevokeRequest request) {
        ReportPermissionRevokeRequest revokeRequest = request == null
                ? new ReportPermissionRevokeRequest() : request;
        if (companyId != null && revokeRequest.getCompanyId() == null) {
            revokeRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(revokeRequest.getReason())) {
            revokeRequest.setReason(reason);
        }
        return revokeRequest;
    }
}
