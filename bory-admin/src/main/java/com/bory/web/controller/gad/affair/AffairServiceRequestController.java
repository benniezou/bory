package com.bory.web.controller.gad.affair;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.affair.service.constants.ServiceRequestPermissions;
import com.bory.gad.affair.service.dto.ServiceEvaluationRequest;
import com.bory.gad.affair.service.dto.ServiceRequestActionRequest;
import com.bory.gad.affair.service.dto.ServiceRequestQuery;
import com.bory.gad.affair.service.dto.ServiceRequestUpsertRequest;
import com.bory.gad.affair.service.service.IServiceRequestService;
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
 * 行政服务申请接口（GAD-09.3 / 09.4 / 09.5）。
 *
 * <p>状态机：DRAFT → SUBMITTED → ACCEPTED/REJECTED；ACCEPTED → PROCESSING；PROCESSING → WAITING_CONFIRM/COMPLETED；
 * WAITING_CONFIRM → COMPLETED（申请人确认）/ PROCESSING（退回重开）；SUBMITTED → WITHDRAWN；
 * DRAFT/SUBMITTED/ACCEPTED/PROCESSING → CANCELLED；COMPLETED 后可评价（仅申请人本人一次）。
 */
@RestController
@RequestMapping("/gad/affair/service-request")
public class AffairServiceRequestController extends BaseController {

    private final IServiceRequestService requestService;

    public AffairServiceRequestController(IServiceRequestService requestService) {
        this.requestService = requestService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ServiceRequestQuery query) {
        return getDataTable(requestService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(requestService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.QUERY + "')")
    @GetMapping("/{id}/handling-records")
    public AjaxResult handlingRecords(@PathVariable("id") Long id,
                                      @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(requestService.handlingRecords(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.QUERY + "')")
    @GetMapping("/{id}/evaluation")
    public AjaxResult evaluation(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(requestService.evaluation(companyId, id));
    }

    // ------------------------------------------------------------ 草稿维护

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.ADD + "')")
    @Log(title = "行政服务申请新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ServiceRequestUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(requestService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.EDIT + "')")
    @Log(title = "行政服务申请修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ServiceRequestUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        requestService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 状态动作

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.SUBMIT + "')")
    @Log(title = "行政服务申请提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        requestService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.REVIEW + "')")
    @Log(title = "行政服务申请受理", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/accept")
    public AjaxResult accept(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) ServiceRequestActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        requestService.accept(companyId, id, commentOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.REVIEW + "')")
    @Log(title = "行政服务申请驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) ServiceRequestActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        requestService.reject(companyId, id, reasonOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.HANDLE + "')")
    @Log(title = "行政服务申请指派", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/assign")
    public AjaxResult assign(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) ServiceRequestActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        requestService.assign(companyId, id, nextHandlerOf(request), remarkOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.HANDLE + "')")
    @Log(title = "行政服务申请转交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/transfer")
    public AjaxResult transfer(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestBody(required = false) ServiceRequestActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        requestService.transfer(companyId, id, nextHandlerOf(request), remarkOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.HANDLE + "')")
    @Log(title = "行政服务申请处理", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/process")
    public AjaxResult process(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) ServiceRequestActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        requestService.process(companyId, id, handlingResultOf(request), remarkOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.HANDLE + "')")
    @Log(title = "行政服务申请等待", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/wait")
    public AjaxResult waitAction(@PathVariable("id") Long id,
                                 @RequestParam("companyId") Long companyId,
                                 @RequestBody(required = false) ServiceRequestActionRequest request,
                                 @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        requestService.waitAction(companyId, id, remarkOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.COMPLETE + "')")
    @Log(title = "行政服务申请完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestBody(required = false) ServiceRequestActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        requestService.complete(companyId, id, resultOf(request), remarkOf(request),
                resultDescriptionOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.CONFIRM + "')")
    @Log(title = "行政服务申请确认完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) ServiceRequestActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        requestService.confirm(companyId, id, commentOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.REOPEN + "')")
    @Log(title = "行政服务申请退回重开", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reopen")
    public AjaxResult reopen(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) ServiceRequestActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        requestService.reopen(companyId, id, remarkOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.WITHDRAW + "')")
    @Log(title = "行政服务申请撤回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/withdraw")
    public AjaxResult withdraw(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestBody(required = false) ServiceRequestActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        requestService.withdraw(companyId, id, reasonOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.CANCEL + "')")
    @Log(title = "行政服务申请取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) ServiceRequestActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        requestService.cancel(companyId, id, reasonOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 评价

    @PreAuthorize("@ss.hasPermi('" + ServiceRequestPermissions.EVALUATE + "')")
    @Log(title = "行政服务申请评价", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/evaluation")
    public AjaxResult evaluate(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestBody ServiceEvaluationRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(requestService.evaluate(companyId, id, request, idempotencyKey));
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

    private static Long nextHandlerOf(ServiceRequestActionRequest request) {
        return request == null ? null : request.getNextHandlerId();
    }

    private static String handlingResultOf(ServiceRequestActionRequest request) {
        return request == null ? null : request.getHandlingResult();
    }

    private static String resultDescriptionOf(ServiceRequestActionRequest request) {
        return request == null ? null : request.getResultDescription();
    }

    private static String reasonOf(ServiceRequestActionRequest request) {
        if (request == null) {
            return null;
        }
        return firstNonBlank(request.getReason(), request.getComment());
    }

    private static String commentOf(ServiceRequestActionRequest request) {
        if (request == null) {
            return null;
        }
        return firstNonBlank(request.getComment(), request.getReason());
    }

    private static String remarkOf(ServiceRequestActionRequest request) {
        if (request == null) {
            return null;
        }
        return firstNonBlank(request.getHandlingRemark(), request.getReason(), request.getComment());
    }

    private static String resultOf(ServiceRequestActionRequest request) {
        if (request == null) {
            return null;
        }
        return firstNonBlank(request.getHandlingResult(), request.getReason(), request.getComment());
    }
}
