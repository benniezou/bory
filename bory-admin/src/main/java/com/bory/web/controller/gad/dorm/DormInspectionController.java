package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.inspection.constants.DormInspectionPermissions;
import com.bory.gad.dorm.inspection.dto.DormInspectionActionRequest;
import com.bory.gad.dorm.inspection.dto.DormInspectionQuery;
import com.bory.gad.dorm.inspection.dto.DormInspectionUpsertRequest;
import com.bory.gad.dorm.inspection.service.IDormInspectionService;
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
 * 宿舍检查执行记录接口（GAD-06 批次6C）：列表、详情、新增、修改、完成（自动生成整改）、复核、取消。
 */
@RestController
@RequestMapping("/gad/dorm/inspection")
public class DormInspectionController extends BaseController {

    private final IDormInspectionService inspectionService;

    public DormInspectionController(IDormInspectionService inspectionService) {
        this.inspectionService = inspectionService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormInspectionQuery query) {
        return getDataTable(inspectionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(inspectionService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionPermissions.ADD + "')")
    @Log(title = "宿舍检查记录新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormInspectionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(inspectionService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionPermissions.EDIT + "')")
    @Log(title = "宿舍检查记录修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormInspectionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        inspectionService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionPermissions.COMPLETE + "')")
    @Log(title = "宿舍检查完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestParam(value = "reason", required = false) String reason,
                               @RequestBody(required = false) DormInspectionActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        DormInspectionActionRequest actionRequest = request == null
                ? new DormInspectionActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        inspectionService.complete(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionPermissions.VERIFY + "')")
    @Log(title = "宿舍检查复核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/verify")
    public AjaxResult verify(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormInspectionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormInspectionActionRequest actionRequest = request == null
                ? new DormInspectionActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        inspectionService.verify(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionPermissions.CANCEL + "')")
    @Log(title = "宿舍检查取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormInspectionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormInspectionActionRequest actionRequest = request == null
                ? new DormInspectionActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        inspectionService.cancel(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
