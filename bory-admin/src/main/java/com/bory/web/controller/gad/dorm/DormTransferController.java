package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.residence.constants.DormTransferPermissions;
import com.bory.gad.dorm.residence.dto.DormTransferActionRequest;
import com.bory.gad.dorm.residence.dto.DormTransferConfirmRequest;
import com.bory.gad.dorm.residence.dto.DormTransferQuery;
import com.bory.gad.dorm.residence.dto.DormTransferUpsertRequest;
import com.bory.gad.dorm.residence.service.IDormTransferService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 调宿接口（GAD-06 批次6B）：草稿维护、提交、人工确认、取消、完成调宿。
 */
@RestController
@RequestMapping("/gad/dorm/transfer")
public class DormTransferController extends BaseController {

    private final IDormTransferService transferService;

    public DormTransferController(IDormTransferService transferService) {
        this.transferService = transferService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormTransferPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormTransferQuery query) {
        return getDataTable(transferService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormTransferPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(transferService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormTransferPermissions.ADD + "')")
    @Log(title = "调宿申请新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormTransferUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(transferService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormTransferPermissions.EDIT + "')")
    @Log(title = "调宿申请修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormTransferUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        transferService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormTransferPermissions.SUBMIT + "')")
    @Log(title = "调宿申请提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        transferService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormTransferPermissions.CONFIRM + "')")
    @Log(title = "调宿申请确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) DormTransferConfirmRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        DormTransferConfirmRequest confirmRequest = request == null
                ? new DormTransferConfirmRequest() : request;
        if (companyId != null && confirmRequest.getCompanyId() == null) {
            confirmRequest.setCompanyId(companyId);
        }
        transferService.confirm(companyId, id, confirmRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormTransferPermissions.CANCEL + "')")
    @Log(title = "调宿申请取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormTransferActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormTransferActionRequest actionRequest = request == null
                ? new DormTransferActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        transferService.cancel(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormTransferPermissions.COMPLETE + "')")
    @Log(title = "调宿完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestParam(value = "reason", required = false) String reason,
                               @RequestBody(required = false) DormTransferActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        DormTransferActionRequest actionRequest = request == null
                ? new DormTransferActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        transferService.complete(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
