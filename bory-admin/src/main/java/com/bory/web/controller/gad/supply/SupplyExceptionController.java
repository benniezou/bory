package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.ExceptionActionRequest;
import com.bory.gad.purchase.dto.ExceptionQuery;
import com.bory.gad.purchase.dto.ExceptionUpsertRequest;
import com.bory.gad.purchase.service.ExceptionService;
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
 * 异常处理工单接口（GAD-02.1.10 §6~§7）。
 *
 * <p>状态动作各走各的端点（分派/处理/结论/复核/关闭/重开/取消/升级），不提供通用 updateStatus；
 * REOPENED 不是常驻状态，重开直接回到 PROCESSING（裁决 4）；
 * 写操作要求 Idempotency-Key 请求头，动作留痕 gad_exception_action + 状态日志。
 */
@RestController
@RequestMapping("/gad/supply/exception")
public class SupplyExceptionController extends BaseController {

    private final ExceptionService exceptionService;

    public SupplyExceptionController(ExceptionService exceptionService) {
        this.exceptionService = exceptionService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXCEPTION_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ExceptionQuery query) {
        return getDataTable(exceptionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXCEPTION_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(exceptionService.detail(companyId, id));
    }

    /** 服务端裁决的可执行动作（状态 × 权限码 × 自审排除）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXCEPTION_QUERY + "')")
    @GetMapping("/{id}/actions")
    public AjaxResult actions(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(exceptionService.availableActions(companyId, id));
    }

    // ------------------------------------------------------------ 工单登记

    /** 新建工单（同源未关闭异常防重，重复时返回既有单号）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXCEPTION_ADD + "')")
    @Log(title = "异常工单新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ExceptionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        AjaxResult r = AjaxResult.success();
        r.put("data", exceptionService.create(request, idempotencyKey));
        return r;
    }

    /** 更正登记信息（标题/明细/严重度/期限），不动状态。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXCEPTION_ADD + "')")
    @Log(title = "异常工单修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ExceptionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        exceptionService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 状态动作

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXCEPTION_ASSIGN + "')")
    @Log(title = "异常工单分派", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/assign")
    public AjaxResult assign(@PathVariable("id") Long id,
                             @RequestBody ExceptionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        AjaxResult r = AjaxResult.success();
        r.put("data", exceptionService.assign(request, idempotencyKey));
        return r;
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXCEPTION_RESOLVE + "')")
    @Log(title = "异常工单开始处理", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/process")
    public AjaxResult process(@PathVariable("id") Long id,
                              @RequestBody ExceptionActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        AjaxResult r = AjaxResult.success();
        r.put("data", exceptionService.process(request, idempotencyKey));
        return r;
    }

    /** 提交处理结论 → RESOLVED（结论必填，RESOLVED ≠ CLOSED）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXCEPTION_RESOLVE + "')")
    @Log(title = "异常工单提交结论", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/resolve")
    public AjaxResult resolve(@PathVariable("id") Long id,
                              @RequestBody ExceptionActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        AjaxResult r = AjaxResult.success();
        r.put("data", exceptionService.resolve(request, idempotencyKey));
        return r;
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXCEPTION_RESOLVE + "')")
    @Log(title = "异常工单提交复核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit-review")
    public AjaxResult submitReview(@PathVariable("id") Long id,
                                   @RequestBody ExceptionActionRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        AjaxResult r = AjaxResult.success();
        r.put("data", exceptionService.submitReview(request, idempotencyKey));
        return r;
    }

    /** 复核通过 → CLOSED（处理人不得复核自己的单）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXCEPTION_REVIEW + "')")
    @Log(title = "异常工单复核通过", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/review")
    public AjaxResult review(@PathVariable("id") Long id,
                             @RequestBody ExceptionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        AjaxResult r = AjaxResult.success();
        r.put("data", exceptionService.review(request, idempotencyKey));
        return r;
    }

    /** 复核驳回 → RETURNED（说明必填）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXCEPTION_REVIEW + "')")
    @Log(title = "异常工单复核驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject-review")
    public AjaxResult rejectReview(@PathVariable("id") Long id,
                                   @RequestBody ExceptionActionRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        AjaxResult r = AjaxResult.success();
        r.put("data", exceptionService.rejectReview(request, idempotencyKey));
        return r;
    }

    /** 人工直接关闭（OPEN 不允许跳关闭，关闭检查清单服务端校验）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXCEPTION_CLOSE + "')")
    @Log(title = "异常工单关闭", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/close")
    public AjaxResult close(@PathVariable("id") Long id,
                            @RequestBody ExceptionActionRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        AjaxResult r = AjaxResult.success();
        r.put("data", exceptionService.close(request, idempotencyKey));
        return r;
    }

    /** 重开：CLOSED 之后返工 → PROCESSING，reopen_count + 1（不写 REOPENED 状态）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXCEPTION_REOPEN + "')")
    @Log(title = "异常工单重开", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reopen")
    public AjaxResult reopen(@PathVariable("id") Long id,
                             @RequestBody ExceptionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        AjaxResult r = AjaxResult.success();
        r.put("data", exceptionService.reopen(request, idempotencyKey));
        return r;
    }

    /** 取消（误报），说明必填。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXCEPTION_CLOSE + "')")
    @Log(title = "异常工单取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestBody ExceptionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        AjaxResult r = AjaxResult.success();
        r.put("data", exceptionService.cancel(request, idempotencyKey));
        return r;
    }

    /** 手动升级：提高 escalation_level，不改业务状态，说明必填。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.EXCEPTION_ASSIGN + "')")
    @Log(title = "异常工单升级", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/escalate")
    public AjaxResult escalate(@PathVariable("id") Long id,
                               @RequestBody ExceptionActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        AjaxResult r = AjaxResult.success();
        r.put("data", exceptionService.escalate(request, idempotencyKey));
        return r;
    }
}
