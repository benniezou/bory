package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.dto.VisitorExportQuery;
import com.bory.gad.visitor.dto.VisitorExportRequest;
import com.bory.gad.visitor.service.VisitorExportService;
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
 * 访客档案导出接口（GAD-05 05.12）。
 *
 * <p>仅白名单字段、手机号掩码、禁止证件号明文；创建要求 Idempotency-Key，
 * 导出动作落数据访问审计与业务留痕。
 */
@RestController
@RequestMapping("/gad/visitor/export")
public class VisitorExportController extends BaseController {

    private final VisitorExportService exportService;

    public VisitorExportController(VisitorExportService exportService) {
        this.exportService = exportService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.EXPORT_MANAGE + "')")
    @GetMapping("/list")
    public TableDataInfo list(VisitorExportQuery query) {
        return getDataTable(exportService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.EXPORT_MANAGE + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id) {
        return AjaxResult.success(exportService.detail( id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.EXPORT_MANAGE + "')")
    @Log(title = "访客档案导出", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping
    public AjaxResult create(@RequestBody VisitorExportRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(exportService.create(request, idempotencyKey));
    }
}
