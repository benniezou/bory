package com.bory.web.controller.gad.affair;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.affair.seal.constants.SealPermissions;
import com.bory.gad.affair.seal.dto.SealQuery;
import com.bory.gad.affair.seal.dto.SealStatusRequest;
import com.bory.gad.affair.seal.dto.SealUpsertRequest;
import com.bory.gad.affair.seal.service.ISealService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 印章档案接口（ADM-09 V2.1）。
 *
 * <p>印章编码由系统自动生成且不可修改；状态：ACTIVE/DISABLED/LOST/REVOKED，
 * 仅 ACTIVE 章程可用于新建用印申请；状态变更与到期日调整等均写入状态历史，不涉及审批流。
 */
@RestController
@RequestMapping("/gad/affair/seal")
public class AffairSealController extends BaseController {

    private final ISealService sealService;

    public AffairSealController(ISealService sealService) {
        this.sealService = sealService;
    }

    @PreAuthorize("@ss.hasPermi('" + SealPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(SealQuery query) {
        return getDataTable(sealService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SealPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id) {
        return AjaxResult.success(sealService.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + SealPermissions.QUERY + "')")
    @GetMapping("/{id}/history")
    public AjaxResult history(@PathVariable("id") Long id) {
        return AjaxResult.success(sealService.history(id));
    }

    @PreAuthorize("@ss.hasPermi('" + SealPermissions.ADD + "')")
    @Log(title = "印章档案新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody SealUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(sealService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SealPermissions.EDIT + "')")
    @Log(title = "印章档案修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody SealUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        sealService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SealPermissions.STATUS + "')")
    @Log(title = "印章档案状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestBody(required = false) SealStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        sealService.changeStatus(id, request == null ? new SealStatusRequest() : request, idempotencyKey);
        return AjaxResult.success();
    }
}
