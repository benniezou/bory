package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.dto.VisitorRestrictionExtendRequest;
import com.bory.gad.visitor.dto.VisitorRestrictionQuery;
import com.bory.gad.visitor.dto.VisitorRestrictionRequest;
import com.bory.gad.visitor.service.VisitorRestrictionService;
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
 * GAD-05.11 访客限制名单接口。
 *
 * <p>新增（PENDING）、复核确认、复核驳回、解除、期限变更各走各的端点；
 * 复核确认由提出人以外的审批人完成；列表/详情读取前先执行到期自动失效维护语句。
 * 新增要求 Idempotency-Key 请求头；companyId 一律必传且服务端只做范围收窄。
 */
@RestController
@RequestMapping("/gad/visitor/restriction")
public class VisitorRestrictionController extends BaseController {

    private final VisitorRestrictionService restrictionService;

    public VisitorRestrictionController(VisitorRestrictionService restrictionService) {
        this.restrictionService = restrictionService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.RESTRICTION_QUERY + "')")
    @GetMapping("/list")
    public TableDataInfo list(VisitorRestrictionQuery query) {
        return getDataTable(restrictionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.RESTRICTION_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(restrictionService.detail(companyId, id));
    }

    // ------------------------------------------------------------ 写入与流转

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.RESTRICTION_ADD + "')")
    @Log(title = "访客限制名单新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VisitorRestrictionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(restrictionService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.RESTRICTION_CONFIRM + "')")
    @Log(title = "访客限制名单复核确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam("version") Integer version,
                              @RequestParam(value = "note", required = false) String note) {
        restrictionService.confirm(companyId, id, version, note);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.RESTRICTION_REJECT + "')")
    @Log(title = "访客限制名单复核驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestParam("reason") String reason) {
        restrictionService.reject(companyId, id, version, reason);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.RESTRICTION_REVOKE + "')")
    @Log(title = "访客限制名单解除", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/revoke")
    public AjaxResult revoke(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestParam("reason") String reason) {
        restrictionService.revoke(companyId, id, version, reason);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.RESTRICTION_EXTEND + "')")
    @Log(title = "访客限制名单期限变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/extend")
    public AjaxResult extend(@PathVariable("id") Long id,
                             @RequestBody VisitorRestrictionExtendRequest request) {
        restrictionService.extend(id, request);
        return AjaxResult.success();
    }
}
