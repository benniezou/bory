package com.bory.web.controller.scm.supplier.portal;

import java.time.LocalDateTime;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos.IdentityBindRequest;
import com.bory.scm.supplier.portal.service.IScmSupplierPortalService;

import jakarta.validation.Valid;

/**
 * SCM G17 供应商门户身份映射与请求幂等日志接口。
 */
@RestController
@RequestMapping("/scm/supplier/portal")
public class ScmSupplierPortalController extends BaseController
{
    private final IScmSupplierPortalService portalService;

    public ScmSupplierPortalController(IScmSupplierPortalService portalService)
    {
        this.portalService = portalService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:portal:identity:list')")
    @GetMapping("/identity/list")
    public TableDataInfo listIdentities(ScmSupplierPortalDtos.IdentityQuery query)
    {
        return getDataTable(portalService.pageIdentities(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:portal:identity:query')")
    @GetMapping("/identity/{identityId}")
    public AjaxResult getIdentity(@PathVariable Long identityId)
    {
        return success(portalService.identityDetail(identityId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:portal:identity:bind')")
    @RepeatSubmit(interval = 5000, message = "门户身份正在绑定，请勿重复提交")
    @Log(title = "SCM供应商门户身份绑定", businessType = BusinessType.INSERT)
    @PostMapping("/identity/bind")
    public AjaxResult bindIdentity(@Valid @RequestBody IdentityBindRequest request)
    {
        IdentityBindRequest authenticated = new IdentityBindRequest(request.portalSystem(),
                request.externalUserId(), request.externalUsername(), request.supplierId(),
                request.supplierContactId(), getUserId(), request.effectiveAt(),
                request.expireAt());
        return success(portalService.bindIdentity(authenticated));
    }

    @PreAuthorize("@ss.hasPermi('supplier:portal:identity:status')")
    @RepeatSubmit(interval = 5000, message = "门户身份状态正在变更，请勿重复提交")
    @Log(title = "SCM供应商门户身份状态", businessType = BusinessType.UPDATE)
    @PostMapping("/identity/{identityId}/status")
    public AjaxResult changeIdentityStatus(@PathVariable Long identityId,
            @Valid @RequestBody ScmSupplierPortalDtos.IdentityStatusChangeRequest request)
    {
        return success(portalService.changeIdentityStatus(identityId, request.identityStatus(),
                request.reason(), getUserId(), LocalDateTime.now()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:portal:request:list')")
    @GetMapping("/request/list")
    public TableDataInfo listRequestLogs(ScmSupplierPortalDtos.RequestLogQuery query)
    {
        return getDataTable(portalService.pageRequestLogs(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:portal:request:query')")
    @GetMapping("/request/{logId}")
    public AjaxResult getRequestLog(@PathVariable Long logId)
    {
        return success(portalService.requestLogDetail(logId));
    }
}
