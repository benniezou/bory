package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.inspection.constants.DormRectificationPermissions;
import com.bory.gad.dorm.inspection.dto.DormRectificationActionRequest;
import com.bory.gad.dorm.inspection.dto.DormRectificationCompleteRequest;
import com.bory.gad.dorm.inspection.dto.DormRectificationQuery;
import com.bory.gad.dorm.inspection.dto.DormRectificationStartRequest;
import com.bory.gad.dorm.inspection.dto.DormRectificationUpsertRequest;
import com.bory.gad.dorm.inspection.service.IDormRectificationService;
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
 * 宿舍整改任务接口（GAD-06 批次6C）：列表、详情、新增、修改、开始、标记逾期、恢复、完成、验收、取消。
 */
@RestController
@RequestMapping("/gad/dorm/rectification")
public class DormRectificationController extends BaseController {

    private final IDormRectificationService rectificationService;

    public DormRectificationController(IDormRectificationService rectificationService) {
        this.rectificationService = rectificationService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormRectificationPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormRectificationQuery query) {
        return getDataTable(rectificationService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormRectificationPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(rectificationService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormRectificationPermissions.ADD + "')")
    @Log(title = "宿舍整改任务新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormRectificationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(rectificationService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormRectificationPermissions.EDIT + "')")
    @Log(title = "宿舍整改任务修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormRectificationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        rectificationService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormRectificationPermissions.START + "')")
    @Log(title = "宿舍整改任务开始处理", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable("id") Long id,
                            @RequestParam(value = "companyId", required = false) Long companyId,
                            @RequestParam(value = "responsibleEmployeeId", required = false)
                            Long responsibleEmployeeId,
                            @RequestParam(value = "correctiveAction", required = false) String correctiveAction,
                            @RequestParam(value = "reason", required = false) String reason,
                            @RequestBody(required = false) DormRectificationStartRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        DormRectificationStartRequest startRequest = request == null
                ? new DormRectificationStartRequest() : request;
        if (companyId != null && startRequest.getCompanyId() == null) {
            startRequest.setCompanyId(companyId);
        }
        if (responsibleEmployeeId != null && startRequest.getResponsibleEmployeeId() == null) {
            startRequest.setResponsibleEmployeeId(responsibleEmployeeId);
        }
        if (StringUtils.hasText(correctiveAction)
                && !StringUtils.hasText(startRequest.getCorrectiveAction())) {
            startRequest.setCorrectiveAction(correctiveAction);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(startRequest.getReason())) {
            startRequest.setReason(reason);
        }
        rectificationService.start(companyId, id, startRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormRectificationPermissions.MARK_OVERDUE + "')")
    @Log(title = "宿舍整改任务标记逾期", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/mark-overdue")
    public AjaxResult markOverdue(@PathVariable("id") Long id,
                                  @RequestParam(value = "companyId", required = false) Long companyId,
                                  @RequestParam(value = "reason", required = false) String reason,
                                  @RequestBody(required = false) DormRectificationActionRequest request,
                                  @RequestHeader(value = "Idempotency-Key", required = false)
                                  String idempotencyKey) {
        DormRectificationActionRequest actionRequest = mergeAction(request, companyId, reason);
        rectificationService.markOverdue(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormRectificationPermissions.RESUME + "')")
    @Log(title = "宿舍整改任务恢复处理", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/resume")
    public AjaxResult resume(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormRectificationActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormRectificationActionRequest actionRequest = mergeAction(request, companyId, reason);
        rectificationService.resume(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormRectificationPermissions.COMPLETE + "')")
    @Log(title = "宿舍整改任务完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestParam(value = "completionNote", required = false) String completionNote,
                               @RequestParam(value = "reason", required = false) String reason,
                               @RequestBody(required = false) DormRectificationCompleteRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        DormRectificationCompleteRequest completeRequest = request == null
                ? new DormRectificationCompleteRequest() : request;
        if (companyId != null && completeRequest.getCompanyId() == null) {
            completeRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(completionNote) && !StringUtils.hasText(completeRequest.getCompletionNote())) {
            completeRequest.setCompletionNote(completionNote);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(completeRequest.getReason())) {
            completeRequest.setReason(reason);
        }
        rectificationService.complete(companyId, id, completeRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormRectificationPermissions.VERIFY + "')")
    @Log(title = "宿舍整改任务验收", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/verify")
    public AjaxResult verify(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormRectificationActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormRectificationActionRequest actionRequest = mergeAction(request, companyId, reason);
        rectificationService.verify(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormRectificationPermissions.CANCEL + "')")
    @Log(title = "宿舍整改任务取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormRectificationActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormRectificationActionRequest actionRequest = mergeAction(request, companyId, reason);
        rectificationService.cancel(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    private static DormRectificationActionRequest mergeAction(DormRectificationActionRequest request,
                                                              Long companyId, String reason) {
        DormRectificationActionRequest actionRequest = request == null
                ? new DormRectificationActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        return actionRequest;
    }
}
