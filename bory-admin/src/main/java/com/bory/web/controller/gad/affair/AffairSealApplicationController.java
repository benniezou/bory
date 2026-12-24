package com.bory.web.controller.gad.affair;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.affair.seal.constants.SealApplicationPermissions;
import com.bory.gad.affair.seal.dto.SealApplicationActionRequest;
import com.bory.gad.affair.seal.dto.SealApplicationFileRequest;
import com.bory.gad.affair.seal.dto.SealApplicationQuery;
import com.bory.gad.affair.seal.dto.SealApplicationUpsertRequest;
import com.bory.gad.affair.seal.service.ISealApplicationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用印申请接口（ADM-09 V2.1）。
 *
 * <p>仅做业务状态管理（DRAFT → PENDING_USE → IN_USE → COMPLETED，可取消为 CANCELLED），
 * 不包含审批/工作流动作；所有状态变化与到期日手工调整写入状态历史。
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
    public AjaxResult detail(@PathVariable("id") Long id) {
        return AjaxResult.success(sealApplicationService.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.QUERY + "')")
    @GetMapping("/{id}/usages")
    public AjaxResult usages(@PathVariable("id") Long id) {
        return AjaxResult.success(sealApplicationService.usages(id));
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.QUERY + "')")
    @GetMapping("/{id}/history")
    public AjaxResult history(@PathVariable("id") Long id) {
        return AjaxResult.success(sealApplicationService.history(id));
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

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.REGISTER + "')")
    @Log(title = "用印申请登记", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/register")
    public AjaxResult register(@PathVariable("id") Long id,
                               @RequestBody(required = false) SealApplicationActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        sealApplicationService.register(id, request == null ? new SealApplicationActionRequest() : request,
                idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.START + "')")
    @Log(title = "用印申请开始用印", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/start-use")
    public AjaxResult startUse(@PathVariable("id") Long id,
                               @RequestBody(required = false) SealApplicationActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        sealApplicationService.startUse(id, request == null ? new SealApplicationActionRequest() : request,
                idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.COMPLETE + "')")
    @Log(title = "用印申请完成用印", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete-use")
    public AjaxResult completeUse(@PathVariable("id") Long id,
                                  @RequestBody(required = false) SealApplicationActionRequest request,
                                  @RequestHeader(value = "Idempotency-Key", required = false)
                                  String idempotencyKey) {
        sealApplicationService.completeUse(id, request == null ? new SealApplicationActionRequest() : request,
                idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.CANCEL + "')")
    @Log(title = "用印申请取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestBody(required = false) SealApplicationActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        sealApplicationService.cancel(id, request == null ? new SealApplicationActionRequest() : request,
                idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.EDIT + "')")
    @Log(title = "用印申请附件上传", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{id}/files")
    public AjaxResult addFile(@PathVariable("id") Long id,
                              @RequestBody SealApplicationFileRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        return AjaxResult.success(sealApplicationService.addFile(id, request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SealApplicationPermissions.EDIT + "')")
    @Log(title = "用印申请附件删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}/files/{relationId}")
    public AjaxResult removeFile(@PathVariable("id") Long id,
                                 @PathVariable("relationId") Long relationId,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        SealApplicationFileRequest request = new SealApplicationFileRequest();
        request.setRelationId(relationId);
        sealApplicationService.removeFile(id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
