package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.StockWarningActionRequest;
import com.bory.gad.purchase.dto.StockWarningQuery;
import com.bory.gad.purchase.service.StockWarningService;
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
 * 安全库存与补货预警接口（GAD-02.2.7）。
 *
 * <p>评估接口按物品阈值生成/刷新预警；预警状态：OPEN → ACKNOWLEDGED → PROCESSING → CLOSED/IGNORED，
 * 已关闭或已忽略可重新打开。
 */
@RestController
@RequestMapping("/gad/supply/stock/warning")
public class SupplyWarningController extends BaseController {

    private final StockWarningService warningService;

    public SupplyWarningController(StockWarningService warningService) {
        this.warningService = warningService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.WARNING_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(StockWarningQuery query) {
        return getDataTable(warningService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.WARNING_VIEW + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id) {
        return AjaxResult.success(warningService.detail( id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.WARNING_VIEW + "')")
    @GetMapping("/{id}/actions")
    public AjaxResult actions(@PathVariable("id") Long id) {
        return AjaxResult.success(warningService.availableActions( id));
    }

    // ------------------------------------------------------------ 评估与处置

    /** 评估当前库存并生成/刷新预警，返回本次触发的预警条数。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.WARNING_EVALUATE + "')")
    @Log(title = "行政库存预警评估", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/evaluate")
    public AjaxResult evaluate(
                               @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(warningService.evaluate( idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.WARNING_ACKNOWLEDGE + "')")
    @Log(title = "行政库存预警确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/acknowledge")
    public AjaxResult acknowledge(@PathVariable("id") Long id,
                                  @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        warningService.acknowledge( id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.WARNING_HANDLE + "')")
    @Log(title = "行政库存预警处理", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/process")
    public AjaxResult process(@PathVariable("id") Long id,
                              @RequestBody(required = false) StockWarningActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        warningService.process( id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.WARNING_CLOSE + "')")
    @Log(title = "行政库存预警关闭", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/close")
    public AjaxResult close(@PathVariable("id") Long id,
                            @RequestBody StockWarningActionRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        warningService.close( id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.WARNING_IGNORE + "')")
    @Log(title = "行政库存预警忽略", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/ignore")
    public AjaxResult ignore(@PathVariable("id") Long id,
                             @RequestBody StockWarningActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        warningService.ignore( id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.WARNING_REOPEN + "')")
    @Log(title = "行政库存预警重开", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reopen")
    public AjaxResult reopen(@PathVariable("id") Long id,
                             @RequestBody(required = false) StockWarningActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        warningService.reopen( id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
