package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.run.constants.ReportRunFilePermissions;
import com.bory.gad.report.run.dto.ReportRunFileActionRequest;
import com.bory.gad.report.run.dto.ReportRunFileBindRequest;
import com.bory.gad.report.run.dto.ReportRunFileQuery;
import com.bory.gad.report.run.service.IReportRunFileService;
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

/** 报表运行结果文件接口（GAD-11 批次9B）：列表、详情、绑定、失效。 */
@RestController
@RequestMapping("/gad/report/run-file")
public class ReportRunFileController extends BaseController {

    private final IReportRunFileService runFileService;

    public ReportRunFileController(IReportRunFileService runFileService) {
        this.runFileService = runFileService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportRunFilePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportRunFileQuery query) {
        return getDataTable(runFileService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportRunFilePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(runFileService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportRunFilePermissions.ADD + "')")
    @Log(title = "报表运行结果文件绑定", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult bind(@RequestBody ReportRunFileBindRequest request,
                           @RequestHeader(value = "Idempotency-Key", required = false)
                           String idempotencyKey) {
        return AjaxResult.success(runFileService.bind(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportRunFilePermissions.INVALIDATE + "')")
    @Log(title = "报表运行结果文件失效", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/invalidate")
    public AjaxResult invalidate(@PathVariable("id") Long id,
                                 @RequestParam(value = "companyId", required = false) Long companyId,
                                 @RequestParam(value = "reason", required = false) String reason,
                                 @RequestBody(required = false) ReportRunFileActionRequest request,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        ReportRunFileActionRequest actionRequest = request == null
                ? new ReportRunFileActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        runFileService.invalidate(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
