package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.residence.constants.DormApplicationPermissions;
import com.bory.gad.dorm.residence.dto.DormApplicationActionRequest;
import com.bory.gad.dorm.residence.dto.DormApplicationConfirmRequest;
import com.bory.gad.dorm.residence.dto.DormApplicationQuery;
import com.bory.gad.dorm.residence.dto.DormApplicationUpsertRequest;
import com.bory.gad.dorm.residence.service.IDormApplicationService;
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
 * 住宿申请接口（GAD-06 批次6B）：草稿维护、提交、人工确认（APPROVED/REJECTED/RETURNED）、取消。
 */
@RestController
@RequestMapping("/gad/dorm/application")
public class DormApplicationController extends BaseController {

    private final IDormApplicationService applicationService;

    public DormApplicationController(IDormApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormApplicationPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormApplicationQuery query) {
        return getDataTable(applicationService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormApplicationPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(applicationService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormApplicationPermissions.ADD + "')")
    @Log(title = "住宿申请新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormApplicationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(applicationService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormApplicationPermissions.EDIT + "')")
    @Log(title = "住宿申请修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormApplicationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        applicationService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormApplicationPermissions.SUBMIT + "')")
    @Log(title = "住宿申请提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        applicationService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormApplicationPermissions.CONFIRM + "')")
    @Log(title = "住宿申请人工确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) DormApplicationConfirmRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        DormApplicationConfirmRequest confirmRequest = request == null
                ? new DormApplicationConfirmRequest() : request;
        if (companyId != null && confirmRequest.getCompanyId() == null) {
            confirmRequest.setCompanyId(companyId);
        }
        applicationService.confirm(companyId, id, confirmRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormApplicationPermissions.CANCEL + "')")
    @Log(title = "住宿申请取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormApplicationActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormApplicationActionRequest actionRequest = request == null
                ? new DormApplicationActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        applicationService.cancel(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
