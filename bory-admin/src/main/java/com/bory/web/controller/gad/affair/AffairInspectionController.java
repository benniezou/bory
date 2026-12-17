package com.bory.web.controller.gad.affair;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.affair.inspection.constants.InspectionPermissions;
import com.bory.gad.affair.inspection.dto.InspectionItemsReplaceRequest;
import com.bory.gad.affair.inspection.dto.InspectionPlanQuery;
import com.bory.gad.affair.inspection.dto.InspectionPlanStatusRequest;
import com.bory.gad.affair.inspection.dto.InspectionPlanUpsertRequest;
import com.bory.gad.affair.inspection.dto.InspectionRecordActionRequest;
import com.bory.gad.affair.inspection.dto.InspectionRecordQuery;
import com.bory.gad.affair.inspection.dto.InspectionRecordUpsertRequest;
import com.bory.gad.affair.inspection.dto.InspectionRectificationCancelRequest;
import com.bory.gad.affair.inspection.dto.InspectionRectificationCompleteRequest;
import com.bory.gad.affair.inspection.dto.InspectionRectificationProcessRequest;
import com.bory.gad.affair.inspection.dto.InspectionRectificationQuery;
import com.bory.gad.affair.inspection.dto.InspectionRectificationRecheckRequest;
import com.bory.gad.affair.inspection.service.IInspectionPlanService;
import com.bory.gad.affair.inspection.service.IInspectionRecordService;
import com.bory.gad.affair.inspection.service.IInspectionRectificationService;
import org.springframework.security.access.prepost.PreAuthorize;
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
 * 行政巡检接口（GAD-09 批次2B：巡检计划/巡检项目/巡检记录/整改记录）。
 *
 * <p>计划状态：DRAFT → ACTIVE → SUSPENDED/CLOSED；SUSPENDED → ACTIVE/CLOSED。
 * 记录状态：DRAFT → COMPLETED → 复核（非巡检人本人）；DRAFT 或未复核 COMPLETED → CANCELLED。
 * 整改状态：OPEN → PROCESSING → WAITING_RECHECK →（复查 PASS）COMPLETED /（复查 FAIL）PROCESSING；
 * 进行中 → CANCELLED。复查人不得为整改责任人本人。
 */
@RestController
@RequestMapping("/gad/affair/inspection")
public class AffairInspectionController extends BaseController {

    private final IInspectionPlanService planService;

    private final IInspectionRecordService recordService;

    private final IInspectionRectificationService rectificationService;

    public AffairInspectionController(IInspectionPlanService planService,
                                      IInspectionRecordService recordService,
                                      IInspectionRectificationService rectificationService) {
        this.planService = planService;
        this.recordService = recordService;
        this.rectificationService = rectificationService;
    }

    // ------------------------------------------------------------ 巡检计划与项目

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.LIST + "')")
    @GetMapping("/plans")
    public TableDataInfo planList(InspectionPlanQuery query) {
        return getDataTable(planService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.QUERY + "')")
    @GetMapping("/plans/{id}")
    public AjaxResult planDetail(@PathVariable("id") Long id,
                                 @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(planService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.PLAN + "')")
    @Log(title = "行政巡检计划新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/plans")
    public AjaxResult createPlan(@RequestBody InspectionPlanUpsertRequest request,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        return AjaxResult.success(planService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.PLAN + "')")
    @Log(title = "行政巡检计划修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/plans/{id}")
    public AjaxResult updatePlan(@PathVariable("id") Long id,
                                 @RequestParam("companyId") Long companyId,
                                 @RequestBody InspectionPlanUpsertRequest request,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        planService.update(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.PLAN + "')")
    @Log(title = "行政巡检计划状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/plans/{id}/status")
    public AjaxResult changePlanStatus(@PathVariable("id") Long id,
                                       @RequestParam("companyId") Long companyId,
                                       @RequestBody(required = false) InspectionPlanStatusRequest request,
                                       @RequestHeader(value = "Idempotency-Key", required = false)
                                       String idempotencyKey) {
        planService.changeStatus(companyId, id, request == null ? null : request.getTargetStatus(),
                idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.QUERY + "')")
    @GetMapping("/plans/{planId}/items")
    public AjaxResult planItems(@PathVariable("planId") Long planId,
                                @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(planService.items(companyId, planId));
    }

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.ITEM + "')")
    @Log(title = "行政巡检项目维护", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/plans/{planId}/items")
    public AjaxResult replacePlanItems(@PathVariable("planId") Long planId,
                                       @RequestParam("companyId") Long companyId,
                                       @RequestBody InspectionItemsReplaceRequest request,
                                       @RequestHeader(value = "Idempotency-Key", required = false)
                                       String idempotencyKey) {
        return AjaxResult.success(planService.replaceItems(companyId, planId, request, idempotencyKey));
    }

    // ------------------------------------------------------------ 巡检记录

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.LIST + "')")
    @GetMapping("/records")
    public TableDataInfo recordList(InspectionRecordQuery query) {
        return getDataTable(recordService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.QUERY + "')")
    @GetMapping("/records/{id}")
    public AjaxResult recordDetail(@PathVariable("id") Long id,
                                   @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(recordService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.RECORD + "')")
    @Log(title = "行政巡检记录新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/records")
    public AjaxResult createRecord(@RequestBody InspectionRecordUpsertRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        return AjaxResult.success(recordService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.RECORD + "')")
    @Log(title = "行政巡检记录修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/records/{id}")
    public AjaxResult updateRecord(@PathVariable("id") Long id,
                                   @RequestParam("companyId") Long companyId,
                                   @RequestBody InspectionRecordUpsertRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        recordService.update(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.RECORD + "')")
    @Log(title = "行政巡检记录提交完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/records/{id}/complete")
    public AjaxResult completeRecord(@PathVariable("id") Long id,
                                     @RequestParam("companyId") Long companyId,
                                     @RequestHeader(value = "Idempotency-Key", required = false)
                                     String idempotencyKey) {
        recordService.complete(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.CONFIRM + "')")
    @Log(title = "行政巡检记录复核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/records/{id}/confirm")
    public AjaxResult confirmRecord(@PathVariable("id") Long id,
                                    @RequestParam("companyId") Long companyId,
                                    @RequestHeader(value = "Idempotency-Key", required = false)
                                    String idempotencyKey) {
        recordService.confirm(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.CANCEL + "')")
    @Log(title = "行政巡检记录取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/records/{id}/cancel")
    public AjaxResult cancelRecord(@PathVariable("id") Long id,
                                   @RequestParam("companyId") Long companyId,
                                   @RequestBody(required = false) InspectionRecordActionRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        recordService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 整改记录

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.LIST + "')")
    @GetMapping("/rectifications")
    public TableDataInfo rectificationList(InspectionRectificationQuery query) {
        return getDataTable(rectificationService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.QUERY + "')")
    @GetMapping("/rectifications/{id}")
    public AjaxResult rectificationDetail(@PathVariable("id") Long id,
                                          @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(rectificationService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.RECTIFY + "')")
    @Log(title = "行政巡检整改处理", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/rectifications/{id}/process")
    public AjaxResult processRectification(@PathVariable("id") Long id,
                                           @RequestParam("companyId") Long companyId,
                                           @RequestBody(required = false)
                                           InspectionRectificationProcessRequest request,
                                           @RequestHeader(value = "Idempotency-Key", required = false)
                                           String idempotencyKey) {
        rectificationService.process(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.RECTIFY + "')")
    @Log(title = "行政巡检整改完成提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/rectifications/{id}/complete")
    public AjaxResult completeRectification(@PathVariable("id") Long id,
                                            @RequestParam("companyId") Long companyId,
                                            @RequestBody InspectionRectificationCompleteRequest request,
                                            @RequestHeader(value = "Idempotency-Key", required = false)
                                            String idempotencyKey) {
        rectificationService.complete(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.RECHECK + "')")
    @Log(title = "行政巡检整改复查", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/rectifications/{id}/recheck")
    public AjaxResult recheckRectification(@PathVariable("id") Long id,
                                           @RequestParam("companyId") Long companyId,
                                           @RequestBody InspectionRectificationRecheckRequest request,
                                           @RequestHeader(value = "Idempotency-Key", required = false)
                                           String idempotencyKey) {
        rectificationService.recheck(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspectionPermissions.RECTIFY + "')")
    @Log(title = "行政巡检整改取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/rectifications/{id}/cancel")
    public AjaxResult cancelRectification(@PathVariable("id") Long id,
                                          @RequestParam("companyId") Long companyId,
                                          @RequestBody(required = false)
                                          InspectionRectificationCancelRequest request,
                                          @RequestHeader(value = "Idempotency-Key", required = false)
                                          String idempotencyKey) {
        rectificationService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
