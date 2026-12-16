package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.dto.VisitorImportBatchRequest;
import com.bory.gad.visitor.dto.VisitorImportQuery;
import com.bory.gad.visitor.service.VisitorImportService;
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
 * 访客历史台账导入接口（GAD-05 05.12）。
 *
 * <p>上传预检（POST /batch，要求 Idempotency-Key）→ 人工确认导入（confirm）/ 取消（cancel）。
 * 仅允许低敏字段，禁止导入证件号；companyId 必传且服务端只做范围收窄。
 */
@RestController
@RequestMapping("/gad/visitor/import")
public class VisitorImportController extends BaseController {

    private final VisitorImportService importService;

    public VisitorImportController(VisitorImportService importService) {
        this.importService = importService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.IMPORT_MANAGE + "')")
    @GetMapping("/batch/list")
    public TableDataInfo list(VisitorImportQuery query) {
        return getDataTable(importService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.IMPORT_MANAGE + "')")
    @GetMapping("/batch/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(importService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.IMPORT_MANAGE + "')")
    @Log(title = "访客导入批次上传预检", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/batch")
    public AjaxResult create(@RequestBody VisitorImportBatchRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(importService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.IMPORT_MANAGE + "')")
    @Log(title = "访客导入确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/batch/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam("version") Integer version) {
        importService.confirm(companyId, id, version);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.IMPORT_MANAGE + "')")
    @Log(title = "访客导入批次取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/batch/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version) {
        importService.cancel(companyId, id, version);
        return AjaxResult.success();
    }
}
