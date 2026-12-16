package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.StockPeriodCloseActionRequest;
import com.bory.gad.purchase.dto.StockPeriodCloseGenerateRequest;
import com.bory.gad.purchase.dto.StockPeriodCloseQuery;
import com.bory.gad.purchase.service.StockPeriodCloseService;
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
 * 库存月结接口（GAD-02.2.7）。
 *
 * <p>状态机：OPEN → CHECKING → CLOSED → REOPENED；生成月结时按期间聚合流水并落快照明细。
 */
@RestController
@RequestMapping("/gad/supply/stock/period-close")
public class SupplyPeriodCloseController extends BaseController {

    private final StockPeriodCloseService periodCloseService;

    public SupplyPeriodCloseController(StockPeriodCloseService periodCloseService) {
        this.periodCloseService = periodCloseService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.PERIOD_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(StockPeriodCloseQuery query) {
        return getDataTable(periodCloseService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.PERIOD_VIEW + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(periodCloseService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.PERIOD_VIEW + "')")
    @GetMapping("/{id}/actions")
    public AjaxResult actions(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(periodCloseService.availableActions(companyId, id));
    }

    // ------------------------------------------------------------ 状态动作

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.PERIOD_GENERATE + "')")
    @Log(title = "行政库存月结生成", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/generate")
    public AjaxResult generate(@RequestBody StockPeriodCloseGenerateRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(periodCloseService.generate(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.PERIOD_CHECK + "')")
    @Log(title = "行政库存月结核对", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/check")
    public AjaxResult check(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        periodCloseService.startCheck(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.PERIOD_CLOSE + "')")
    @Log(title = "行政库存月结关闭", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/close")
    public AjaxResult close(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        periodCloseService.closePeriod(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.PERIOD_REOPEN + "')")
    @Log(title = "行政库存月结重开", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reopen")
    public AjaxResult reopen(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody StockPeriodCloseActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        periodCloseService.reopen(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
