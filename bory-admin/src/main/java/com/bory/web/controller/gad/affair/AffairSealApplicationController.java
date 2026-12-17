package com.bory.web.controller.gad.affair;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.affair.seal.constants.SealApplicationPermissions;
import com.bory.gad.affair.seal.dto.SealApplicationActionRequest;
import com.bory.gad.affair.seal.dto.SealApplicationQuery;
import com.bory.gad.affair.seal.dto.SealApplicationReviewRequest;
import com.bory.gad.affair.seal.dto.SealApplicationUpsertRequest;
import com.bory.gad.affair.seal.dto.SealApplicationUseRequest;
import com.bory.gad.affair.seal.service.ISealApplicationService;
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
 * 用印申请接口（GAD-09 批次2B）。
 *
 * <p>申请状态：DRAFT/RETURNED → SUBMITTED → APPROVED/REJECTED/RETURNED；APPROVED → USED（实际用印）；
 * DRAFT/SUBMITTED/APPROVED/RETURNED → CANCELLED。审核人不得为申请人或制单人本人，
 * 实际用印人不得为申请人或审核人本人。
 */
@RestController
@RequestMapping("/gad/affair/seal-application")
public class AffairSealApplicationController extends BaseController {

    private final ISealApplicationService sealApplicationService;

    public AffairSealApplicationController(ISealApplicationService sealApplicationService) {
        this.sealApplicationService = sealApplicationService;
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(SealApplicationQuery query) {
        return getDataTable(sealApplicationService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(sealApplicationService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.QUERY + "')")
    @GetMapping("/{id}/usages")
    public AjaxResult usages(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(sealApplicationService.usages(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.ADD + "')")
    @Log(title = "用印申请新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody SealApplicationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(sealApplicationService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.EDIT + "')")
    @Log(title = "用印申请修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody SealApplicationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        sealApplicationService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.SUBMIT + "')")
    @Log(title = "用印申请提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        sealApplicationService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.REVIEW + "')")
    @Log(title = "用印申请审核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/review")
    public AjaxResult review(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody SealApplicationReviewRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        sealApplicationService.review(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.CONFIRM + "')")
    @Log(title = "用印申请确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        sealApplicationService.confirm(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.CANCEL + "')")
    @Log(title = "用印申请取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) SealApplicationActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        sealApplicationService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.USE + "')")
    @Log(title = "用印申请实际用印", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/use")
    public AjaxResult use(@PathVariable("id") Long id,
                          @RequestParam("companyId") Long companyId,
                          @RequestBody(required = false) SealApplicationUseRequest request,
                          @RequestHeader(value = "Idempotency-Key", required = false)
                          String idempotencyKey) {
        return AjaxResult.success(sealApplicationService.use(companyId, id, request, idempotencyKey));
    }
}
