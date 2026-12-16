package com.bory.web.controller.gad.base;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.gad.base.audit.constants.AuditPermissions;
import com.bory.gad.base.audit.dto.AuditQuery;
import com.bory.gad.base.audit.service.IOperationAuditService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GAD-01 公共操作审计接口（批次 01 公共基础表）。
 *
 * <p>只读查询：审计记录由各业务模块通过 IOperationAuditService.record 直接写入，不提供手工新增入口。
 */
@RestController
@RequestMapping("/gad/base/operation-audit")
public class GadOperationAuditController extends BaseController {

    private final IOperationAuditService operationAuditService;

    public GadOperationAuditController(IOperationAuditService operationAuditService) {
        this.operationAuditService = operationAuditService;
    }

    @PreAuthorize("@ss.hasPermi('" + AuditPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(AuditQuery query) {
        return getDataTable(operationAuditService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + AuditPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(operationAuditService.detail(companyId, id));
    }
}
