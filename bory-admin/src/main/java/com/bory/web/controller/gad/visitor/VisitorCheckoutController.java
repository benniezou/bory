package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.dto.CheckoutOverdueVerifyRequest;
import com.bory.gad.visitor.dto.CheckoutQuery;
import com.bory.gad.visitor.dto.CheckoutRequest;
import com.bory.gad.visitor.service.VisitorCheckoutService;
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
 * GAD-05.10 访客离厂管理接口。
 *
 * <p>离厂登记、超时待核实列表、超时核实离访各走各的端点，没有通用改状态入口；
 * 离厂登记要求 Idempotency-Key 请求头，companyId 一律必传且服务端只做范围收窄。
 */
@RestController
@RequestMapping("/gad/visitor/checkout")
public class VisitorCheckoutController extends BaseController {

    private final VisitorCheckoutService checkoutService;

    public VisitorCheckoutController(VisitorCheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.CHECKOUT_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CheckoutQuery query) {
        return getDataTable(checkoutService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.CHECKOUT_QUERY + "')")
    @GetMapping("/pending-overdue")
    public AjaxResult pendingOverdue(@RequestParam("companyId") Long companyId) {
        return AjaxResult.success(checkoutService.pendingOverdue(companyId));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.CHECKOUT_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(checkoutService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.CHECKOUT_ADD + "')")
    @Log(title = "访客离厂登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody CheckoutRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(checkoutService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.CHECKOUT_VERIFY + "')")
    @Log(title = "访客超时核实离访", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/overdue-verify")
    public AjaxResult overdueVerify(@RequestBody CheckoutOverdueVerifyRequest request) {
        return AjaxResult.success(checkoutService.overdueVerify(request));
    }
}
