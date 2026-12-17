package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.fee.constants.DormBillPermissions;
import com.bory.gad.dorm.fee.dto.DormBillActionRequest;
import com.bory.gad.dorm.fee.dto.DormBillPaymentRequest;
import com.bory.gad.dorm.fee.dto.DormBillQuery;
import com.bory.gad.dorm.fee.dto.DormBillUpsertRequest;
import com.bory.gad.dorm.fee.service.IDormBillService;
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

import java.math.BigDecimal;

/**
 * 宿舍费用账单接口（GAD-06 批次6D）：列表、详情、新增、修改（仅 DRAFT）、确认、发布、收款、作废。
 */
@RestController
@RequestMapping("/gad/dorm/bill")
public class DormBillController extends BaseController {

    private final IDormBillService billService;

    public DormBillController(IDormBillService billService) {
        this.billService = billService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormBillPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormBillQuery query) {
        return getDataTable(billService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormBillPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(billService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormBillPermissions.ADD + "')")
    @Log(title = "宿舍费用账单新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormBillUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(billService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormBillPermissions.EDIT + "')")
    @Log(title = "宿舍费用账单修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormBillUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        billService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormBillPermissions.CONFIRM + "')")
    @Log(title = "宿舍费用账单确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestParam(value = "reason", required = false) String reason,
                              @RequestBody(required = false) DormBillActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        DormBillActionRequest actionRequest = request == null ? new DormBillActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        billService.confirm(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormBillPermissions.ISSUE + "')")
    @Log(title = "宿舍费用账单发布", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/issue")
    public AjaxResult issue(@PathVariable("id") Long id,
                            @RequestParam(value = "companyId", required = false) Long companyId,
                            @RequestParam(value = "reason", required = false) String reason,
                            @RequestBody(required = false) DormBillActionRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        DormBillActionRequest actionRequest = request == null ? new DormBillActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        billService.issue(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormBillPermissions.PAYMENT + "')")
    @Log(title = "宿舍费用账单收款", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/payment")
    public AjaxResult recordPayment(@PathVariable("id") Long id,
                                    @RequestParam(value = "companyId", required = false) Long companyId,
                                    @RequestParam(value = "paymentAmount", required = false) BigDecimal paymentAmount,
                                    @RequestParam(value = "reason", required = false) String reason,
                                    @RequestBody(required = false) DormBillPaymentRequest request,
                                    @RequestHeader(value = "Idempotency-Key", required = false)
                                    String idempotencyKey) {
        DormBillPaymentRequest paymentRequest = request == null ? new DormBillPaymentRequest() : request;
        if (companyId != null && paymentRequest.getCompanyId() == null) {
            paymentRequest.setCompanyId(companyId);
        }
        if (paymentAmount != null && paymentRequest.getPaymentAmount() == null) {
            paymentRequest.setPaymentAmount(paymentAmount);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(paymentRequest.getReason())) {
            paymentRequest.setReason(reason);
        }
        billService.recordPayment(companyId, id, paymentRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormBillPermissions.VOID + "')")
    @Log(title = "宿舍费用账单作废", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/void")
    public AjaxResult voidBill(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestParam(value = "reason", required = false) String reason,
                               @RequestBody(required = false) DormBillActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        DormBillActionRequest actionRequest = request == null ? new DormBillActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        billService.voidBill(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
