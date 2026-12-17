package com.bory.web.controller.gad.canteen;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.canteen.finance.constants.CanteenExpenseSyncPermissions;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncCollectRequest;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncFailRequest;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncLogQuery;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncReverseRequest;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncSuccessRequest;
import com.bory.gad.canteen.finance.service.ICanteenExpenseSyncService;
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
 * 餐厅费用归集交接接口（GAD-07 批次7C：gad_canteen_expense_sync_log，GAD-10 交接协议）。
 *
 * <p>GAD-10 尚未实现，本批仅提供幂等交接协议与载荷快照：发起归集（sync_key=GAD-CANTEEN-EXPENSE-{expenseId}，
 * 同公司唯一，重复发起复用 PENDING/FAILED 记录刷新快照并 attempt+1）、成功/失败回写、
 * 冲销（仅 SUCCESS/SYNCED → REVERSED，保留 gad10_expense_id/gad10_synced_at 追踪）与只读对账。
 */
@RestController
@RequestMapping("/gad/canteen/expense-sync")
public class CanteenExpenseSyncController extends BaseController {

    private final ICanteenExpenseSyncService expenseSyncService;

    public CanteenExpenseSyncController(ICanteenExpenseSyncService expenseSyncService) {
        this.expenseSyncService = expenseSyncService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenExpenseSyncPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenExpenseSyncLogQuery query) {
        return getDataTable(expenseSyncService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenExpenseSyncPermissions.CHECK + "')")
    @GetMapping("/check")
    public AjaxResult check(@RequestParam("companyId") Long companyId,
                            @RequestParam("expenseId") Long expenseId) {
        return AjaxResult.success(expenseSyncService.check(companyId, expenseId));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenExpenseSyncPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(expenseSyncService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenExpenseSyncPermissions.COLLECT + "')")
    @Log(title = "餐厅费用归集发起", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/collect")
    public AjaxResult collect(@RequestBody CanteenExpenseSyncCollectRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        return AjaxResult.success(expenseSyncService.collect(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenExpenseSyncPermissions.MARK_SUCCESS + "')")
    @Log(title = "餐厅费用归集成功回写", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/mark-success")
    public AjaxResult markSuccess(@PathVariable("id") Long id,
                                  @RequestParam("companyId") Long companyId,
                                  @RequestBody(required = false) CanteenExpenseSyncSuccessRequest request,
                                  @RequestHeader(value = "Idempotency-Key", required = false)
                                  String idempotencyKey) {
        expenseSyncService.markSuccess(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenExpenseSyncPermissions.MARK_FAILED + "')")
    @Log(title = "餐厅费用归集失败回写", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/mark-failed")
    public AjaxResult markFailed(@PathVariable("id") Long id,
                                 @RequestParam("companyId") Long companyId,
                                 @RequestParam(value = "resultMessage", required = false)
                                 String resultMessage,
                                 @RequestBody(required = false) CanteenExpenseSyncFailRequest request,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        CanteenExpenseSyncFailRequest failRequest = request == null
                ? new CanteenExpenseSyncFailRequest() : request;
        if (StringUtils.hasText(resultMessage) && !StringUtils.hasText(failRequest.getResultMessage())) {
            failRequest.setResultMessage(resultMessage);
        }
        expenseSyncService.markFailed(companyId, id, failRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenExpenseSyncPermissions.REVERSE + "')")
    @Log(title = "餐厅费用归集冲销", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reverse")
    public AjaxResult reverse(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam(value = "reason", required = false) String reason,
                              @RequestBody(required = false) CanteenExpenseSyncReverseRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        CanteenExpenseSyncReverseRequest reverseRequest = request == null
                ? new CanteenExpenseSyncReverseRequest() : request;
        if (StringUtils.hasText(reason) && !StringUtils.hasText(reverseRequest.getReason())) {
            reverseRequest.setReason(reason);
        }
        expenseSyncService.reverse(companyId, id, reverseRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
