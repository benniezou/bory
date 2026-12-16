package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.StockReturnLineInput;
import com.bory.gad.purchase.dto.StockReturnQuery;
import com.bory.gad.purchase.dto.StockReturnUpsertRequest;
import com.bory.gad.purchase.service.StockReturnService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 库存退库接口（GAD-02.2.3，仅 STOCK_RETURN）。
 *
 * <p>双状态动作各走各的端点：提交 → 入库检查（review）→ 库存确认（过账），另有取消/删除；
 * 检查人 ≠ 制单人/退用人、确认人 ≠ 制单人/退用人/检查人均由服务端校验。
 */
@RestController
@RequestMapping("/gad/supply/return")
public class SupplyReturnController extends BaseController {

    private final StockReturnService returnService;

    public SupplyReturnController(StockReturnService returnService) {
        this.returnService = returnService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.RETURN_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(StockReturnQuery query) {
        return getDataTable(returnService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.RETURN_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(returnService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.RETURN_QUERY + "')")
    @GetMapping("/{id}/actions")
    public AjaxResult actions(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(returnService.availableActions(companyId, id));
    }

    // ------------------------------------------------------------ 单据维护

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.RETURN_ADD + "')")
    @Log(title = "行政退库单新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody StockReturnUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(returnService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.RETURN_ADD + "')")
    @Log(title = "行政退库单修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody StockReturnUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        returnService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 状态动作

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.RETURN_ADD + "')")
    @Log(title = "行政退库单提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        returnService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    /** 入库检查：检查段数量与质量状况在此写入（RETURN-011 检查动作独立于填单）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.RETURN_CONFIRM + "')")
    @Log(title = "行政退库入库检查", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/review")
    public AjaxResult review(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam(value = "comment", required = false) String comment,
                             @RequestBody List<StockReturnLineInput> lines,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        returnService.review(companyId, id, lines, comment, idempotencyKey);
        return AjaxResult.success();
    }

    /** 库存确认过账：三分类回补 + 流水 + 原单行回写，单事务。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.RETURN_CONFIRM + "')")
    @Log(title = "行政退库确认过账", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        returnService.confirm(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.RETURN_CONFIRM + "')")
    @Log(title = "行政退库单取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("reason") String reason,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        returnService.cancel(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.RETURN_ADD + "')")
    @Log(title = "行政退库单删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        returnService.remove(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }
}
