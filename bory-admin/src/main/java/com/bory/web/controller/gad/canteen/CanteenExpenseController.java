package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.finance.constants.CanteenExpensePermissions;
import com.bory.gad.canteen.finance.dto.CanteenExpenseActionRequest;
import com.bory.gad.canteen.finance.dto.CanteenExpenseQuery;
import com.bory.gad.canteen.finance.dto.CanteenExpenseUpsertRequest;
import com.bory.gad.canteen.finance.service.ICanteenExpenseService;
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
 * 餐厅日常费用接口（GAD-07 批次7C：gad_canteen_expense）。
 *
 * <p>费用编号由系统生成（GAD-CEX + 6 位序列）不允许手工指定；仅草稿可编辑/确认，确认人不能与创建人相同，
 * 确认后金额不可变；DRAFT/CONFIRMED 可作废（已归集/已冲销须先冲销归集）；不做物理删除；
 * 写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/canteen/expense")
public class CanteenExpenseController extends BaseController {

    private final ICanteenExpenseService expenseService;

    public CanteenExpenseController(ICanteenExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenExpensePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenExpenseQuery query) {
        return getDataTable(expenseService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenExpensePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(expenseService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenExpensePermissions.ADD + "')")
    @Log(title = "餐厅日常费用新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody CanteenExpenseUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(expenseService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenExpensePermissions.EDIT + "')")
    @Log(title = "餐厅日常费用修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody CanteenExpenseUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        expenseService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenExpensePermissions.CONFIRM + "')")
    @Log(title = "餐厅日常费用确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam(value = "reason", required = false) String reason,
                              @RequestBody(required = false) CanteenExpenseActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        CanteenExpenseActionRequest actionRequest = request == null
                ? new CanteenExpenseActionRequest() : request;
        if (actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        expenseService.confirm(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenExpensePermissions.CANCEL + "')")
    @Log(title = "餐厅日常费用作废", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) CanteenExpenseActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        CanteenExpenseActionRequest actionRequest = request == null
                ? new CanteenExpenseActionRequest() : request;
        if (actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        expenseService.cancel(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
