package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.dto.ExtensionQuery;
import com.bory.gad.visitor.dto.ExtensionRequest;
import com.bory.gad.visitor.service.VisitorExtensionService;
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
 * GAD-05.10 访客延期离厂接口。
 *
 * <p>延期申请与确认（APPROVED/REJECTED）各走各的端点，批准后延长到访登记预计离开时间；
 * 创建要求 Idempotency-Key 请求头，companyId 一律必传且服务端只做范围收窄。
 */
@RestController
@RequestMapping("/gad/visitor/extension")
public class VisitorExtensionController extends BaseController {

    private final VisitorExtensionService extensionService;

    public VisitorExtensionController(VisitorExtensionService extensionService) {
        this.extensionService = extensionService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.EXTENSION_QUERY + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExtensionQuery query) {
        return getDataTable(extensionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.EXTENSION_ADD + "')")
    @Log(title = "访客延期离厂申请", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ExtensionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(extensionService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.EXTENSION_APPROVE + "')")
    @Log(title = "访客延期离厂确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/approve")
    public AjaxResult approve(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam("version") Integer version,
                              @RequestParam("decision") String decision,
                              @RequestParam(value = "comment", required = false) String comment) {
        extensionService.approve(companyId, id, version, decision, comment);
        return AjaxResult.success();
    }
}
