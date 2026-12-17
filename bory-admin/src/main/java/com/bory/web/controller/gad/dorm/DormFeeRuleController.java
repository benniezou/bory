package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.fee.constants.DormFeeRulePermissions;
import com.bory.gad.dorm.fee.dto.DormFeeRuleQuery;
import com.bory.gad.dorm.fee.dto.DormFeeRuleStatusRequest;
import com.bory.gad.dorm.fee.dto.DormFeeRuleUpsertRequest;
import com.bory.gad.dorm.fee.service.IDormFeeRuleService;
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
 * 宿舍收费标准接口（GAD-06 批次6D）：列表、详情、新增、修改（仅 DRAFT）、状态流转。
 */
@RestController
@RequestMapping("/gad/dorm/fee-rule")
public class DormFeeRuleController extends BaseController {

    private final IDormFeeRuleService feeRuleService;

    public DormFeeRuleController(IDormFeeRuleService feeRuleService) {
        this.feeRuleService = feeRuleService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormFeeRulePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormFeeRuleQuery query) {
        return getDataTable(feeRuleService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormFeeRulePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(feeRuleService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormFeeRulePermissions.ADD + "')")
    @Log(title = "宿舍收费标准新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormFeeRuleUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(feeRuleService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormFeeRulePermissions.EDIT + "')")
    @Log(title = "宿舍收费标准修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormFeeRuleUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        feeRuleService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormFeeRulePermissions.STATUS + "')")
    @Log(title = "宿舍收费标准状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) DormFeeRuleStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        DormFeeRuleStatusRequest statusRequest = request == null
                ? new DormFeeRuleStatusRequest() : request;
        if (companyId != null && statusRequest.getCompanyId() == null) {
            statusRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(status) && !StringUtils.hasText(statusRequest.getStatus())) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(statusRequest.getReason())) {
            statusRequest.setReason(reason);
        }
        feeRuleService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
