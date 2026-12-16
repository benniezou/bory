package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.dto.VisitorExceptionQuery;
import com.bory.gad.visitor.dto.VisitorExceptionRequest;
import com.bory.gad.visitor.service.VisitorExceptionService;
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
 * GAD-05.11 访客异常事件接口。
 *
 * <p>登记、受理、解决、复核关闭各走各的端点，没有通用 updateStatus；
 * 每次流转同事务写状态日志与业务变更历史。登记要求 Idempotency-Key 请求头；
 * companyId 一律必传且服务端只做范围收窄。
 */
@RestController
@RequestMapping("/gad/visitor/exception")
public class VisitorExceptionController extends BaseController {

    private final VisitorExceptionService exceptionService;

    public VisitorExceptionController(VisitorExceptionService exceptionService) {
        this.exceptionService = exceptionService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.EXCEPTION_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VisitorExceptionQuery query) {
        return getDataTable(exceptionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.EXCEPTION_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(exceptionService.detail(companyId, id));
    }

    // ------------------------------------------------------------ 写入与流转

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.EXCEPTION_ADD + "')")
    @Log(title = "访客异常登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VisitorExceptionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(exceptionService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.EXCEPTION_PROCESS + "')")
    @Log(title = "访客异常处理", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/process")
    public AjaxResult process(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam("version") Integer version,
                              @RequestParam(value = "assignedTo", required = false) Long assignedTo) {
        exceptionService.process(companyId, id, version, assignedTo);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.EXCEPTION_RESOLVE + "')")
    @Log(title = "访客异常解决", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/resolve")
    public AjaxResult resolve(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam("version") Integer version,
                              @RequestParam("resolution") String resolution) {
        exceptionService.resolve(companyId, id, version, resolution);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.EXCEPTION_VERIFY + "')")
    @Log(title = "访客异常复核关闭", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/verify")
    public AjaxResult verify(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestParam(value = "comment", required = false) String comment) {
        exceptionService.verify(companyId, id, version, comment);
        return AjaxResult.success();
    }
}
