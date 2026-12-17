package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.safety.constants.ForkliftOperationPermissions;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationAbnormalRequest;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationActionRequest;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationCompleteRequest;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationCreateRequest;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationQuery;
import com.bory.gad.vehicle.safety.service.IForkliftOperationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 叉车操作运行记录接口（GAD-08 批次3C）。
 *
 * <p>登记前校验操作人员档案类型/状态/资格/有效期及有效叉车证；
 * 状态流转：IN_PROGRESS → COMPLETED / ABNORMAL / CANCELLED（均为终态）。
 */
@RestController
@RequestMapping("/gad/vehicle/forklift")
public class ForkliftOperationController extends BaseController {

    private final IForkliftOperationService forkliftService;

    public ForkliftOperationController(IForkliftOperationService forkliftService) {
        this.forkliftService = forkliftService;
    }

    @PreAuthorize("@ss.hasPermi('" + ForkliftOperationPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ForkliftOperationQuery query) {
        return getDataTable(forkliftService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ForkliftOperationPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(forkliftService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ForkliftOperationPermissions.ADD + "')")
    @Log(title = "叉车运行记录新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ForkliftOperationCreateRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(forkliftService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ForkliftOperationPermissions.COMPLETE + "')")
    @Log(title = "叉车运行完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestBody ForkliftOperationCompleteRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        forkliftService.complete(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ForkliftOperationPermissions.ABNORMAL + "')")
    @Log(title = "叉车异常登记", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/abnormal")
    public AjaxResult abnormal(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestBody ForkliftOperationAbnormalRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        forkliftService.abnormal(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ForkliftOperationPermissions.CANCEL + "')")
    @Log(title = "叉车运行取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) ForkliftOperationActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        forkliftService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
