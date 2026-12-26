package com.bory.web.controller.eam.inspection;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.eam.inspection.constants.InspPermissions;
import com.bory.eam.inspection.dto.InspActionRequest;
import com.bory.eam.inspection.service.InspRectificationService;
import com.bory.eam.inspection.support.InspIdempotency;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** 统一巡检/保养异常整改接口。 */
@RestController
@RequestMapping("/eam/insp/rectifications")
public class InspRectificationController extends BaseController {

    private final InspRectificationService service;
    private final InspIdempotency idem;

    public InspRectificationController(InspRectificationService service, InspIdempotency idem) {
        this.service = service;
        this.idem = idem;
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.RECTIFICATION_LIST + "')")
    @GetMapping
    public TableDataInfo page(@RequestParam(required = false) Integer pageNum,
                              @RequestParam(required = false) Integer pageSize,
                              @RequestParam(required = false) String businessDomain,
                              @RequestParam(required = false) String status,
                              @RequestParam(required = false) String sourceType,
                              @RequestParam(required = false) String abnormalLevel,
                              @RequestParam(required = false) Long responsibleUserId,
                              @RequestParam(required = false) String objectType,
                              @RequestParam(required = false) Long objectId,
                              @RequestParam(required = false) String keyword) {
        return getDataTable(service.pageRectifications(pageNum, pageSize, businessDomain, status, sourceType,
                abnormalLevel, responsibleUserId, objectType, objectId, keyword));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.RECTIFICATION_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable Long id) {
        return AjaxResult.success(service.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.RECTIFICATION_ASSIGN + "')")
    @Log(title = "整改指派", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/assign")
    public AjaxResult assign(@PathVariable Long id, @RequestBody InspActionRequest body,
                             @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_RECT_ASSIGN", key, body, () -> service.assign(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.RECTIFICATION_HANDLE + "')")
    @Log(title = "整改进度更新", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/progress")
    public AjaxResult progress(@PathVariable Long id, @RequestBody InspActionRequest body,
                               @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_RECT_PROGRESS", key, body, () -> service.updateProgress(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.RECTIFICATION_SUBMIT + "')")
    @Log(title = "整改提交复查", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable Long id, @RequestBody InspActionRequest body,
                             @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_RECT_SUBMIT", key, body, () -> service.submit(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.RECTIFICATION_REVIEW + "')")
    @Log(title = "整改复查", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/review")
    public AjaxResult review(@PathVariable Long id, @RequestBody InspActionRequest body,
                             @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_RECT_REVIEW", key, body, () -> service.review(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.RECTIFICATION_CANCEL + "')")
    @Log(title = "整改取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable Long id, @RequestBody InspActionRequest body,
                             @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_RECT_CANCEL", key, body, () -> service.cancel(id, body == null ? null : body.getReason()));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.RECTIFICATION_HANDLE + "')")
    @Log(title = "整改附件登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{id}/files")
    public AjaxResult addFile(@PathVariable Long id, @RequestBody InspActionRequest body,
                              @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        Long fileId = idem.execute("INSP_RECT_FILE", key, body, () -> service.addFile(id, body));
        return AjaxResult.success(fileId);
    }
}
