package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.fee.constants.DormExpenseSyncPermissions;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncFailRequest;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncLogQuery;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncReverseRequest;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncSuccessRequest;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncTriggerRequest;
import com.bory.gad.dorm.fee.service.IDormExpenseSyncService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 宿舍费用归集交接接口（GAD-06 批次6D：gad_dormitory_expense_sync_log，07.6 #6）。
 *
 * <p>GAD-10 尚未实现，仅提供幂等交接协议与载荷快照：发起归集（sync_key=GAD-DORM-BILL-{billId}，同公司唯一，
 * 重复发起复用 PENDING/FAILED 记录刷新快照并 attempt+1）、独立重试入口、成功/失败回写、
 * 冲销（仅 SUCCESS/SYNCED → REVERSED，保留 gad10_expense_id 追踪）与只读对账。
 */
@RestController
@RequestMapping("/gad/dorm/expense-sync")
public class DormExpenseSyncController extends BaseController {

    private final IDormExpenseSyncService expenseSyncService;

    public DormExpenseSyncController(IDormExpenseSyncService expenseSyncService) {
        this.expenseSyncService = expenseSyncService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormExpenseSyncPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormExpenseSyncLogQuery query) {
        return getDataTable(expenseSyncService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormExpenseSyncPermissions.CHECK + "')")
    @GetMapping("/check")
    public AjaxResult check(@RequestParam("companyId") Long companyId,
                            @RequestParam("billId") Long billId) {
        return AjaxResult.success(expenseSyncService.check(companyId, billId));
    }

    @PreAuthorize("@ss.hasPermi('" + DormExpenseSyncPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(expenseSyncService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormExpenseSyncPermissions.TRIGGER + "')")
    @Log(title = "宿舍费用归集发起", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/trigger")
    public AjaxResult trigger(@RequestBody DormExpenseSyncTriggerRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        return AjaxResult.success(expenseSyncService.trigger(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormExpenseSyncPermissions.RETRY + "')")
    @Log(title = "宿舍费用归集重试", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/retry")
    public AjaxResult retry(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        expenseSyncService.retry(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormExpenseSyncPermissions.SUCCESS + "')")
    @Log(title = "宿舍费用归集成功回写", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/success")
    public AjaxResult markSuccess(@PathVariable("id") Long id,
                                  @RequestParam("companyId") Long companyId,
                                  @RequestBody(required = false) DormExpenseSyncSuccessRequest request,
                                  @RequestHeader(value = "Idempotency-Key", required = false)
                                  String idempotencyKey) {
        expenseSyncService.markSuccess(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormExpenseSyncPermissions.FAIL + "')")
    @Log(title = "宿舍费用归集失败回写", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/fail")
    public AjaxResult markFailed(@PathVariable("id") Long id,
                                 @RequestParam("companyId") Long companyId,
                                 @RequestParam(value = "resultMessage", required = false) String resultMessage,
                                 @RequestBody(required = false) DormExpenseSyncFailRequest request,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        DormExpenseSyncFailRequest failRequest = request == null
                ? new DormExpenseSyncFailRequest() : request;
        if (StringUtils.hasText(resultMessage) && !StringUtils.hasText(failRequest.getResultMessage())) {
            failRequest.setResultMessage(resultMessage);
        }
        expenseSyncService.markFailed(companyId, id, failRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormExpenseSyncPermissions.REVERSE + "')")
    @Log(title = "宿舍费用归集冲销", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reverse")
    public AjaxResult reverse(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam(value = "reason", required = false) String reason,
                              @RequestBody(required = false) DormExpenseSyncReverseRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        DormExpenseSyncReverseRequest reverseRequest = request == null
                ? new DormExpenseSyncReverseRequest() : request;
        if (StringUtils.hasText(reason) && !StringUtils.hasText(reverseRequest.getReason())) {
            reverseRequest.setReason(reason);
        }
        expenseSyncService.reverse(companyId, id, reverseRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
