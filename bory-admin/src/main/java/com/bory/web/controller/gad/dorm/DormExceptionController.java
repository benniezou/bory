package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.daily.constants.DormExceptionPermissions;
import com.bory.gad.dorm.daily.dto.DormExceptionActionRequest;
import com.bory.gad.dorm.daily.dto.DormExceptionAssignRequest;
import com.bory.gad.dorm.daily.dto.DormExceptionQuery;
import com.bory.gad.dorm.daily.dto.DormExceptionResolveRequest;
import com.bory.gad.dorm.daily.dto.DormExceptionUpsertRequest;
import com.bory.gad.dorm.daily.service.IDormExceptionService;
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
 * 宿舍业务异常记录接口（GAD-06 批次6E）：列表、详情、新增、修改、指派、解决、复核关闭。
 */
@RestController
@RequestMapping("/gad/dorm/exception")
public class DormExceptionController extends BaseController {

    private final IDormExceptionService exceptionService;

    public DormExceptionController(IDormExceptionService exceptionService) {
        this.exceptionService = exceptionService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormExceptionPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormExceptionQuery query) {
        return getDataTable(exceptionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormExceptionPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(exceptionService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormExceptionPermissions.ADD + "')")
    @Log(title = "宿舍业务异常记录新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormExceptionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(exceptionService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormExceptionPermissions.EDIT + "')")
    @Log(title = "宿舍业务异常记录修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormExceptionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        exceptionService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormExceptionPermissions.ASSIGN + "')")
    @Log(title = "宿舍业务异常指派", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/assign")
    public AjaxResult assign(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "assignedTo", required = false) Long assignedTo,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormExceptionAssignRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormExceptionAssignRequest assignRequest = request == null
                ? new DormExceptionAssignRequest() : request;
        if (companyId != null && assignRequest.getCompanyId() == null) {
            assignRequest.setCompanyId(companyId);
        }
        if (assignedTo != null && assignRequest.getAssignedTo() == null) {
            assignRequest.setAssignedTo(assignedTo);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(assignRequest.getReason())) {
            assignRequest.setReason(reason);
        }
        exceptionService.assign(companyId, id, assignRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormExceptionPermissions.RESOLVE + "')")
    @Log(title = "宿舍业务异常解决", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/resolve")
    public AjaxResult resolve(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestParam(value = "reason", required = false) String reason,
                              @RequestBody(required = false) DormExceptionResolveRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        DormExceptionResolveRequest resolveRequest = request == null
                ? new DormExceptionResolveRequest() : request;
        if (companyId != null && resolveRequest.getCompanyId() == null) {
            resolveRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(resolveRequest.getReason())) {
            resolveRequest.setReason(reason);
        }
        exceptionService.resolve(companyId, id, resolveRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormExceptionPermissions.VERIFY + "')")
    @Log(title = "宿舍业务异常复核关闭", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/verify")
    public AjaxResult verify(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormExceptionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormExceptionActionRequest actionRequest = request == null
                ? new DormExceptionActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        exceptionService.verify(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
