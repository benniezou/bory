package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.ReconciliationDiffUpsertRequest;
import com.bory.gad.purchase.service.ReconciliationService;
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
 * 行政采购对账差异接口（GAD-02.1.8 §11）。
 *
 * <p>登记 / 更正 / 转处理 / 关闭各走各的端点，状态由动作驱动并同事务留痕。
 * 期间结转不提供 HTTP 入口：结转是月结编排内的动作（run 内同事务触发），避免手工跳过月结滚账。
 */
@RestController
@RequestMapping("/gad/supply/reconciliation")
public class SupplyReconciliationController extends BaseController {

    private final ReconciliationService reconciliationService;

    public SupplyReconciliationController(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_RECONCILE + "')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam("companyId") Long companyId,
                              @RequestParam(value = "periodKey", required = false) String periodKey,
                              @RequestParam(value = "currentPeriodKey", required = false) String currentPeriodKey,
                              @RequestParam(value = "status", required = false) String status,
                              @RequestParam(value = "diffType", required = false) String diffType,
                              @RequestParam(value = "overdueOnly", required = false) Integer overdueOnly,
                              @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                              @RequestParam(value = "pageSize", defaultValue = "10") long pageSize) {
        return getDataTable(reconciliationService.page(companyId, periodKey, currentPeriodKey, status,
                diffType, overdueOnly, pageNum, pageSize));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_RECONCILE + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(reconciliationService.detail(companyId, id));
    }

    /** 结转清单：某期间之前仍未结的差异（月结准备与 PR-10 用）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_RECONCILE + "')")
    @GetMapping("/carry-list")
    public AjaxResult carryList(@RequestParam("companyId") Long companyId,
                                @RequestParam("periodKey") String periodKey) {
        return AjaxResult.success(reconciliationService.carryList(companyId, periodKey));
    }

    // ------------------------------------------------------------ 差异动作

    /** 差异登记（手工或月结比对后补录）；财务侧缺失留 null，不填 0。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_RECONCILE + "')")
    @Log(title = "行政采购对账差异登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult register(@RequestBody ReconciliationDiffUpsertRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(reconciliationService.register(request, idempotencyKey));
    }

    /** 更正左右口径 / 维度 / 责任人，不动状态轨；已关闭差异不可改。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_RECONCILE + "')")
    @Log(title = "行政采购对账差异更正", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                            @RequestBody ReconciliationDiffUpsertRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        reconciliationService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_RECONCILE + "')")
    @Log(title = "行政采购对账差异转处理", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/process")
    public AjaxResult process(@PathVariable("id") Long id,
                             @RequestBody ReconciliationDiffUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        reconciliationService.startProcess(request, idempotencyKey);
        return AjaxResult.success();
    }

    /** 关闭差异：处理结论必填（AC8-E08），只有 CLOSED 才从清单消失。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.LEDGER_DIFF_CLOSE + "')")
    @Log(title = "行政采购对账差异关闭", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/close")
    public AjaxResult close(@PathVariable("id") Long id,
                           @RequestBody ReconciliationDiffUpsertRequest request,
                           @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        reconciliationService.close(request, idempotencyKey);
        return AjaxResult.success();
    }
}
