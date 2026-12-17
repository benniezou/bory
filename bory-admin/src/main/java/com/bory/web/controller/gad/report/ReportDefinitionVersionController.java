package com.bory.web.controller.gad.report;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.gad.report.catalog.constants.ReportDefinitionVersionPermissions;
import com.bory.gad.report.catalog.dto.ReportDefinitionVersionQuery;
import com.bory.gad.report.catalog.service.IReportDefinitionVersionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 报表版本历史接口（GAD-11 批次9A，append-only 快照）：仅提供列表与详情查询。 */
@RestController
@RequestMapping("/gad/report/definition-version")
public class ReportDefinitionVersionController extends BaseController {

    private final IReportDefinitionVersionService versionService;

    public ReportDefinitionVersionController(IReportDefinitionVersionService versionService) {
        this.versionService = versionService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDefinitionVersionPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportDefinitionVersionQuery query) {
        return getDataTable(versionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDefinitionVersionPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(versionService.detail(companyId, id));
    }
}
