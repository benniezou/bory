package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.base.constants.CanteenEligibilityRulePermissions;
import com.bory.gad.canteen.base.dto.CanteenEligibilityRuleQuery;
import com.bory.gad.canteen.base.dto.CanteenEligibilityRuleUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.service.ICanteenEligibilityRuleService;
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
 * 员工就餐资格规则接口（GAD-07 批次7A）。
 *
 * <p>规则编码公司内唯一且不可修改；启用中的规则不允许修改；写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/canteen/eligibility-rule")
public class CanteenEligibilityRuleController extends BaseController {

    private final ICanteenEligibilityRuleService eligibilityRuleService;

    public CanteenEligibilityRuleController(ICanteenEligibilityRuleService eligibilityRuleService) {
        this.eligibilityRuleService = eligibilityRuleService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenEligibilityRulePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenEligibilityRuleQuery query) {
        return getDataTable(eligibilityRuleService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenEligibilityRulePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(eligibilityRuleService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenEligibilityRulePermissions.ADD + "')")
    @Log(title = "就餐资格规则新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody CanteenEligibilityRuleUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(eligibilityRuleService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenEligibilityRulePermissions.EDIT + "')")
    @Log(title = "就餐资格规则修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody CanteenEligibilityRuleUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        eligibilityRuleService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenEligibilityRulePermissions.STATUS + "')")
    @Log(title = "就餐资格规则状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "targetStatus", required = false) String targetStatus,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) CanteenStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        CanteenStatusRequest statusRequest = request == null ? new CanteenStatusRequest() : request;
        if (StringUtils.hasText(targetStatus)) {
            statusRequest.setTargetStatus(targetStatus);
        }
        if (StringUtils.hasText(status)) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason)) {
            statusRequest.setReason(reason);
        }
        eligibilityRuleService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
