package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.meal.constants.CanteenSubsidyRulePermissions;
import com.bory.gad.canteen.meal.dto.CanteenSubsidyRuleQuery;
import com.bory.gad.canteen.meal.dto.CanteenSubsidyRuleUpsertRequest;
import com.bory.gad.canteen.meal.service.ICanteenSubsidyRuleService;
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
 * 员工餐饮补贴标准接口（GAD-07 批次7B）。
 *
 * <p>新建固定为草稿；仅草稿允许修改；编码创建后不可修改；写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/canteen/subsidy-rule")
public class CanteenSubsidyRuleController extends BaseController {

    private final ICanteenSubsidyRuleService subsidyRuleService;

    public CanteenSubsidyRuleController(ICanteenSubsidyRuleService subsidyRuleService) {
        this.subsidyRuleService = subsidyRuleService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenSubsidyRulePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenSubsidyRuleQuery query) {
        return getDataTable(subsidyRuleService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenSubsidyRulePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(subsidyRuleService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenSubsidyRulePermissions.ADD + "')")
    @Log(title = "员工餐饮补贴标准新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody CanteenSubsidyRuleUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(subsidyRuleService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenSubsidyRulePermissions.EDIT + "')")
    @Log(title = "员工餐饮补贴标准修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody CanteenSubsidyRuleUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        subsidyRuleService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenSubsidyRulePermissions.STATUS + "')")
    @Log(title = "员工餐饮补贴标准状态变更", businessType = BusinessType.UPDATE)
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
        subsidyRuleService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
