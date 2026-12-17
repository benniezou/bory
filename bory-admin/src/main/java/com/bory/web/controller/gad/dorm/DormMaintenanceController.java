package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.maintenance.constants.DormMaintenancePermissions;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceActionRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceAssignRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceCompleteRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceQuery;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceStartRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceUpsertRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceVerifyRequest;
import com.bory.gad.dorm.maintenance.service.IDormMaintenanceService;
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
 * 宿舍维修接口（GAD-06 批次6C）：列表、详情、新增、修改、指派、开始、完成、验收、取消。
 */
@RestController
@RequestMapping("/gad/dorm/maintenance")
public class DormMaintenanceController extends BaseController {

    private final IDormMaintenanceService maintenanceService;

    public DormMaintenanceController(IDormMaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormMaintenancePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormMaintenanceQuery query) {
        return getDataTable(maintenanceService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormMaintenancePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(maintenanceService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormMaintenancePermissions.ADD + "')")
    @Log(title = "宿舍维修申请新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormMaintenanceUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(maintenanceService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormMaintenancePermissions.EDIT + "')")
    @Log(title = "宿舍维修申请修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormMaintenanceUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        maintenanceService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormMaintenancePermissions.ASSIGN + "')")
    @Log(title = "宿舍维修指派", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/assign")
    public AjaxResult assign(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "assignedTo", required = false) Long assignedTo,
                             @RequestParam(value = "serviceProviderId", required = false) Long serviceProviderId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormMaintenanceAssignRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormMaintenanceAssignRequest assignRequest = request == null
                ? new DormMaintenanceAssignRequest() : request;
        if (companyId != null && assignRequest.getCompanyId() == null) {
            assignRequest.setCompanyId(companyId);
        }
        if (assignedTo != null && assignRequest.getAssignedTo() == null) {
            assignRequest.setAssignedTo(assignedTo);
        }
        if (serviceProviderId != null && assignRequest.getServiceProviderId() == null) {
            assignRequest.setServiceProviderId(serviceProviderId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(assignRequest.getReason())) {
            assignRequest.setReason(reason);
        }
        maintenanceService.assign(companyId, id, assignRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormMaintenancePermissions.START + "')")
    @Log(title = "宿舍维修开始", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable("id") Long id,
                            @RequestParam(value = "companyId", required = false) Long companyId,
                            @RequestParam(value = "reason", required = false) String reason,
                            @RequestBody(required = false) DormMaintenanceStartRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        DormMaintenanceStartRequest startRequest = request == null
                ? new DormMaintenanceStartRequest() : request;
        if (companyId != null && startRequest.getCompanyId() == null) {
            startRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(startRequest.getReason())) {
            startRequest.setReason(reason);
        }
        maintenanceService.start(companyId, id, startRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormMaintenancePermissions.COMPLETE + "')")
    @Log(title = "宿舍维修完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestParam(value = "reason", required = false) String reason,
                               @RequestBody(required = false) DormMaintenanceCompleteRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        DormMaintenanceCompleteRequest completeRequest = request == null
                ? new DormMaintenanceCompleteRequest() : request;
        if (companyId != null && completeRequest.getCompanyId() == null) {
            completeRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(completeRequest.getReason())) {
            completeRequest.setReason(reason);
        }
        maintenanceService.complete(companyId, id, completeRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormMaintenancePermissions.VERIFY + "')")
    @Log(title = "宿舍维修验收", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/verify")
    public AjaxResult verify(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormMaintenanceVerifyRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormMaintenanceVerifyRequest verifyRequest = request == null
                ? new DormMaintenanceVerifyRequest() : request;
        if (companyId != null && verifyRequest.getCompanyId() == null) {
            verifyRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(verifyRequest.getReason())) {
            verifyRequest.setReason(reason);
        }
        maintenanceService.verify(companyId, id, verifyRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormMaintenancePermissions.CANCEL + "')")
    @Log(title = "宿舍维修取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormMaintenanceActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormMaintenanceActionRequest actionRequest = request == null
                ? new DormMaintenanceActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        maintenanceService.cancel(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
