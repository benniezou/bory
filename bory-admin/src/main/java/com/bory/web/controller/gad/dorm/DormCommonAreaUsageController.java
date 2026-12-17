package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.daily.constants.DormCommonAreaUsagePermissions;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageActionRequest;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageCompleteRequest;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageQuery;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageStartRequest;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageUpsertRequest;
import com.bory.gad.dorm.daily.service.IDormCommonAreaUsageService;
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
 * 宿舍公共区域使用记录接口（GAD-06 批次6E）：列表、详情、新增、修改、确认、拒绝、取消、开始使用、完成使用。
 */
@RestController
@RequestMapping("/gad/dorm/common-area-usage")
public class DormCommonAreaUsageController extends BaseController {

    private final IDormCommonAreaUsageService commonAreaUsageService;

    public DormCommonAreaUsageController(IDormCommonAreaUsageService commonAreaUsageService) {
        this.commonAreaUsageService = commonAreaUsageService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormCommonAreaUsagePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormCommonAreaUsageQuery query) {
        return getDataTable(commonAreaUsageService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormCommonAreaUsagePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(commonAreaUsageService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormCommonAreaUsagePermissions.ADD + "')")
    @Log(title = "宿舍公共区域使用记录新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormCommonAreaUsageUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(commonAreaUsageService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormCommonAreaUsagePermissions.EDIT + "')")
    @Log(title = "宿舍公共区域使用记录修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormCommonAreaUsageUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        commonAreaUsageService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormCommonAreaUsagePermissions.CONFIRM + "')")
    @Log(title = "宿舍公共区域使用确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestParam(value = "reason", required = false) String reason,
                              @RequestBody(required = false) DormCommonAreaUsageActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        DormCommonAreaUsageActionRequest actionRequest = request == null
                ? new DormCommonAreaUsageActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        commonAreaUsageService.confirm(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormCommonAreaUsagePermissions.REJECT + "')")
    @Log(title = "宿舍公共区域使用拒绝", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormCommonAreaUsageActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormCommonAreaUsageActionRequest actionRequest = request == null
                ? new DormCommonAreaUsageActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        commonAreaUsageService.reject(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormCommonAreaUsagePermissions.CANCEL + "')")
    @Log(title = "宿舍公共区域使用取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormCommonAreaUsageActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormCommonAreaUsageActionRequest actionRequest = request == null
                ? new DormCommonAreaUsageActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        commonAreaUsageService.cancel(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormCommonAreaUsagePermissions.START + "')")
    @Log(title = "宿舍公共区域开始使用", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable("id") Long id,
                            @RequestParam(value = "companyId", required = false) Long companyId,
                            @RequestParam(value = "reason", required = false) String reason,
                            @RequestBody(required = false) DormCommonAreaUsageStartRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        DormCommonAreaUsageStartRequest startRequest = request == null
                ? new DormCommonAreaUsageStartRequest() : request;
        if (companyId != null && startRequest.getCompanyId() == null) {
            startRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(startRequest.getReason())) {
            startRequest.setReason(reason);
        }
        commonAreaUsageService.start(companyId, id, startRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormCommonAreaUsagePermissions.COMPLETE + "')")
    @Log(title = "宿舍公共区域完成使用", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestParam(value = "reason", required = false) String reason,
                               @RequestBody(required = false) DormCommonAreaUsageCompleteRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        DormCommonAreaUsageCompleteRequest completeRequest = request == null
                ? new DormCommonAreaUsageCompleteRequest() : request;
        if (companyId != null && completeRequest.getCompanyId() == null) {
            completeRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(completeRequest.getReason())) {
            completeRequest.setReason(reason);
        }
        commonAreaUsageService.complete(companyId, id, completeRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
