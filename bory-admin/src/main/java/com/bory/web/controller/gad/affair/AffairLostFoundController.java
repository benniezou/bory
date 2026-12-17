package com.bory.web.controller.gad.affair;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.affair.lostfound.constants.LostFoundPermissions;
import com.bory.gad.affair.lostfound.dto.LostFoundActionRequest;
import com.bory.gad.affair.lostfound.dto.LostFoundClaimQuery;
import com.bory.gad.affair.lostfound.dto.LostFoundClaimRequest;
import com.bory.gad.affair.lostfound.dto.LostFoundRecordQuery;
import com.bory.gad.affair.lostfound.dto.LostFoundRecordUpsertRequest;
import com.bory.gad.affair.lostfound.service.ILostFoundService;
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
 * 失物招领接口（GAD-09.18 / 09.19）。
 *
 * <p>失物记录：REGISTERED → STORED → CLAIM_PENDING → CLAIMED/RETURNED；STORED → TRANSFERRED/DESTROYED；
 * 终态 → CLOSED。认领申请：SUBMITTED → VERIFIED → APPROVED/REJECTED；APPROVED → DELIVERED → 确认领取；
 * SUBMITTED/VERIFIED → CANCELLED。核验人与审核人不得为认领人本人，审核人不得为身份核验人。
 */
@RestController
@RequestMapping("/gad/affair/lost-found")
public class AffairLostFoundController extends BaseController {

    private final ILostFoundService lostFoundService;

    public AffairLostFoundController(ILostFoundService lostFoundService) {
        this.lostFoundService = lostFoundService;
    }

    // ------------------------------------------------------------ 失物记录

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(LostFoundRecordQuery query) {
        return getDataTable(lostFoundService.pageRecords(query));
    }

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult recordDetail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(lostFoundService.recordDetail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.CLAIM_QUERY + "')")
    @GetMapping("/{id}/claims")
    public AjaxResult claimsByRecord(@PathVariable("id") Long id,
                                     @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(lostFoundService.claimsByRecord(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.ADD + "')")
    @Log(title = "失物招领登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult createRecord(@RequestBody LostFoundRecordUpsertRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        return AjaxResult.success(lostFoundService.createRecord(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.EDIT + "')")
    @Log(title = "失物招领修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult updateRecord(@PathVariable("id") Long id,
                                   @RequestBody LostFoundRecordUpsertRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        request.setId(id);
        lostFoundService.updateRecord(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.STORE + "')")
    @Log(title = "失物入库保管", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/store")
    public AjaxResult storeRecord(@PathVariable("id") Long id,
                                  @RequestParam("companyId") Long companyId,
                                  @RequestBody(required = false) LostFoundActionRequest request,
                                  @RequestHeader(value = "Idempotency-Key", required = false)
                                  String idempotencyKey) {
        lostFoundService.storeRecord(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.TRANSFER + "')")
    @Log(title = "失物移交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/transfer")
    public AjaxResult transferRecord(@PathVariable("id") Long id,
                                     @RequestParam("companyId") Long companyId,
                                     @RequestBody(required = false) LostFoundActionRequest request,
                                     @RequestHeader(value = "Idempotency-Key", required = false)
                                     String idempotencyKey) {
        lostFoundService.transferRecord(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.DESTROY + "')")
    @Log(title = "失物销毁", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/destroy")
    public AjaxResult destroyRecord(@PathVariable("id") Long id,
                                    @RequestParam("companyId") Long companyId,
                                    @RequestBody(required = false) LostFoundActionRequest request,
                                    @RequestHeader(value = "Idempotency-Key", required = false)
                                    String idempotencyKey) {
        lostFoundService.destroyRecord(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.CLOSE + "')")
    @Log(title = "失物关闭", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/close")
    public AjaxResult closeRecord(@PathVariable("id") Long id,
                                  @RequestParam("companyId") Long companyId,
                                  @RequestBody(required = false) LostFoundActionRequest request,
                                  @RequestHeader(value = "Idempotency-Key", required = false)
                                  String idempotencyKey) {
        lostFoundService.closeRecord(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 认领申请

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.CLAIM_QUERY + "')")
    @GetMapping("/claims")
    public TableDataInfo claimList(LostFoundClaimQuery query) {
        return getDataTable(lostFoundService.pageClaims(query));
    }

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.CLAIM_QUERY + "')")
    @GetMapping("/claims/{claimId}")
    public AjaxResult claimDetail(@PathVariable("claimId") Long claimId,
                                  @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(lostFoundService.claimDetail(companyId, claimId));
    }

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.CLAIM + "')")
    @Log(title = "失物认领申请", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/claims")
    public AjaxResult submitClaim(@RequestBody LostFoundClaimRequest request,
                                  @RequestHeader(value = "Idempotency-Key", required = false)
                                  String idempotencyKey) {
        return AjaxResult.success(lostFoundService.submitClaim(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.VERIFY + "')")
    @Log(title = "失物认领身份核验", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/claims/{claimId}/verify")
    public AjaxResult verifyClaim(@PathVariable("claimId") Long claimId,
                                  @RequestParam("companyId") Long companyId,
                                  @RequestBody(required = false) LostFoundActionRequest request,
                                  @RequestHeader(value = "Idempotency-Key", required = false)
                                  String idempotencyKey) {
        lostFoundService.verifyClaim(companyId, claimId, remarkOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.REVIEW + "')")
    @Log(title = "失物认领审批通过", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/claims/{claimId}/approve")
    public AjaxResult approveClaim(@PathVariable("claimId") Long claimId,
                                   @RequestParam("companyId") Long companyId,
                                   @RequestBody(required = false) LostFoundActionRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        lostFoundService.approveClaim(companyId, claimId, commentOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.REVIEW + "')")
    @Log(title = "失物认领驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/claims/{claimId}/reject")
    public AjaxResult rejectClaim(@PathVariable("claimId") Long claimId,
                                  @RequestParam("companyId") Long companyId,
                                  @RequestBody(required = false) LostFoundActionRequest request,
                                  @RequestHeader(value = "Idempotency-Key", required = false)
                                  String idempotencyKey) {
        lostFoundService.rejectClaim(companyId, claimId, reasonOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.DELIVER + "')")
    @Log(title = "失物认领交付", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/claims/{claimId}/deliver")
    public AjaxResult deliverClaim(@PathVariable("claimId") Long claimId,
                                   @RequestParam("companyId") Long companyId,
                                   @RequestBody(required = false) LostFoundActionRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        lostFoundService.deliverClaim(companyId, claimId, remarkOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.CONFIRM + "')")
    @Log(title = "失物认领确认领取", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/claims/{claimId}/confirm")
    public AjaxResult confirmClaim(@PathVariable("claimId") Long claimId,
                                   @RequestParam("companyId") Long companyId,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        lostFoundService.confirmClaim(companyId, claimId, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + LostFoundPermissions.CANCEL + "')")
    @Log(title = "失物认领取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/claims/{claimId}/cancel")
    public AjaxResult cancelClaim(@PathVariable("claimId") Long claimId,
                                  @RequestParam("companyId") Long companyId,
                                  @RequestBody(required = false) LostFoundActionRequest request,
                                  @RequestHeader(value = "Idempotency-Key", required = false)
                                  String idempotencyKey) {
        lostFoundService.cancelClaim(companyId, claimId, reasonOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
        }
        return null;
    }

    private static String reasonOf(LostFoundActionRequest request) {
        if (request == null) {
            return null;
        }
        return firstNonBlank(request.getReason(), request.getComment(), request.getRemark());
    }

    private static String commentOf(LostFoundActionRequest request) {
        if (request == null) {
            return null;
        }
        return firstNonBlank(request.getComment(), request.getReason(), request.getRemark());
    }

    private static String remarkOf(LostFoundActionRequest request) {
        if (request == null) {
            return null;
        }
        return firstNonBlank(request.getRemark(), request.getReason(), request.getComment());
    }
}
