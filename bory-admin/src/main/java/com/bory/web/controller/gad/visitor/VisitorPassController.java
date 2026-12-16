package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.dto.VisitorPassExtendRequest;
import com.bory.gad.visitor.dto.VisitorPassIssueRequest;
import com.bory.gad.visitor.dto.VisitorPassQuery;
import com.bory.gad.visitor.service.VisitorPassService;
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
 * GAD-05.7 访客通行证接口。
 *
 * <p>发放、归还、撤销、延期、挂失各走各的端点，每次变更同事务写变更历史；
 * 发放要求 Idempotency-Key 请求头，companyId 一律必传且服务端只做范围收窄。
 */
@RestController
@RequestMapping("/gad/visitor/pass")
public class VisitorPassController extends BaseController {

    private final VisitorPassService passService;

    public VisitorPassController(VisitorPassService passService) {
        this.passService = passService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.PASS_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VisitorPassQuery query) {
        return getDataTable(passService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.PASS_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(passService.detail(companyId, id));
    }

    /** 通行凭证：仅 ACTIVE 且未过期可签发，返回签名载荷。 */
    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.PASS_QUERY + "')")
    @GetMapping("/{id}/credential")
    public AjaxResult credential(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(passService.credential(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.PASS_ISSUE + "')")
    @Log(title = "访客通行证发放", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VisitorPassIssueRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(passService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.PASS_RETURN + "')")
    @Log(title = "访客通行证归还", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/return")
    public AjaxResult returnPass(@PathVariable("id") Long id,
                                 @RequestParam("companyId") Long companyId,
                                 @RequestParam("version") Integer version) {
        passService.returnPass(companyId, id, version);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.PASS_REVOKE + "')")
    @Log(title = "访客通行证撤销", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/revoke")
    public AjaxResult revoke(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestParam("reason") String reason) {
        passService.revoke(companyId, id, version, reason);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.PASS_EXTEND + "')")
    @Log(title = "访客通行证延期", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/extend")
    public AjaxResult extend(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestParam("newValidTo") String newValidTo,
                             @RequestParam("reason") String reason) {
        VisitorPassExtendRequest request = new VisitorPassExtendRequest();
        request.setId(id);
        request.setCompanyId(companyId);
        request.setVersion(version);
        request.setNewValidTo(newValidTo);
        request.setReason(reason);
        passService.extend(request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.PASS_LOST + "')")
    @Log(title = "访客通行证挂失", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/lost")
    public AjaxResult lost(@PathVariable("id") Long id,
                           @RequestParam("companyId") Long companyId,
                           @RequestParam("version") Integer version,
                           @RequestParam(value = "reason", required = false) String reason) {
        passService.markLost(companyId, id, version, reason);
        return AjaxResult.success();
    }
}
