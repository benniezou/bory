package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.dto.BelongingCheckRequest;
import com.bory.gad.visitor.dto.BelongingQuery;
import com.bory.gad.visitor.dto.BelongingRequest;
import com.bory.gad.visitor.service.VisitorBelongingService;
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
 * GAD-05.9 访客携带物品登记与出入核对接口。
 *
 * <p>登记、放行确认（APPROVED/REJECTED）、出入核对（ENTRY/EXIT）各走各的端点；
 * 创建要求 Idempotency-Key 请求头，companyId 一律必传且服务端只做范围收窄。
 */
@RestController
@RequestMapping("/gad/visitor/belonging")
public class VisitorBelongingController extends BaseController {

    private final VisitorBelongingService belongingService;

    public VisitorBelongingController(VisitorBelongingService belongingService) {
        this.belongingService = belongingService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.BELONGING_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(BelongingQuery query) {
        return getDataTable(belongingService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.BELONGING_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(belongingService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.BELONGING_ADD + "')")
    @Log(title = "访客物品登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody BelongingRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(belongingService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.BELONGING_APPROVE + "')")
    @Log(title = "访客物品放行确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/approve")
    public AjaxResult approve(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam("version") Integer version,
                              @RequestParam("result") String result,
                              @RequestParam(value = "remark", required = false) String remark) {
        belongingService.approve(companyId, id, version, result, remark);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.BELONGING_CHECK + "')")
    @Log(title = "访客物品出入核对", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/check")
    public AjaxResult check(@PathVariable("id") Long id,
                            @RequestBody BelongingCheckRequest request) {
        belongingService.check(id, request);
        return AjaxResult.success();
    }
}
