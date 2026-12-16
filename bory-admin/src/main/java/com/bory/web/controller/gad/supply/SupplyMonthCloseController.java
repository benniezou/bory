package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.MonthCloseQuery;
import com.bory.gad.purchase.dto.MonthCloseUpsertRequest;
import com.bory.gad.purchase.service.MonthCloseService;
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
 * 行政采购月度结账接口（GAD-02.1.8 §8~§12）。
 *
 * <p>结账是人工触发的动作，没有定时任务：生成快照走 /run，提交 / 复核 / 反结账各走各的端点，
 * 不提供通用改状态入口。写操作要求 Idempotency-Key，重复提交由服务端幂等表拦截。
 */
@RestController
@RequestMapping("/gad/supply/month-close")
public class SupplyMonthCloseController extends BaseController {

    private final MonthCloseService monthCloseService;

    public SupplyMonthCloseController(MonthCloseService monthCloseService) {
        this.monthCloseService = monthCloseService;
    }

    // ------------------------------------------------------------ 查询

    /** 批次列表：默认只出当前有效批次，includeHistory=1 才带 SUPERSEDED / CANCELLED 历史。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.CLOSE_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MonthCloseQuery query) {
        return getDataTable(monthCloseService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.CLOSE_LIST + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(monthCloseService.detail(companyId, id));
    }

    /** 冻结快照：报表与追溯只认快照不认现值（§12）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.CLOSE_LIST + "')")
    @GetMapping("/{id}/snapshots")
    public AjaxResult snapshots(@PathVariable("id") Long id,
                                @RequestParam("companyId") Long companyId,
                                @RequestParam(value = "snapshotType", required = false) String snapshotType) {
        return AjaxResult.success(monthCloseService.snapshots(companyId, id, snapshotType));
    }

    /** 已锁期间清单：报表标注「已结账」口径用。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.CLOSE_LIST + "')")
    @GetMapping("/closed-periods")
    public AjaxResult closedPeriods(@RequestParam("companyId") Long companyId) {
        return AjaxResult.success(monthCloseService.closedPeriods(companyId));
    }

    // ------------------------------------------------------------ 结账动作

    /** 生成 / 重跑结账批次与快照；已生效期间拒绝重跑，需先反结账。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.CLOSE_SUBMIT + "')")
    @Log(title = "行政采购月度结账快照", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/run")
    public AjaxResult run(@RequestBody MonthCloseUpsertRequest request,
                          @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(monthCloseService.run(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.CLOSE_SUBMIT + "')")
    @Log(title = "行政采购月结提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        monthCloseService.submit(companyId, id, version, idempotencyKey);
        return AjaxResult.success();
    }

    /** 复核：approved=true 时批次固化为 PROVISIONAL / FINAL，期间锁生效；复核人不得是提交人。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.CLOSE_REVIEW + "')")
    @Log(title = "行政采购月结复核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/review")
    public AjaxResult review(@PathVariable("id") Long id,
                             @RequestBody MonthCloseUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        monthCloseService.review(request, idempotencyKey);
        return AjaxResult.success();
    }

    /** 反结账：批次转 CANCELLED、期间恢复可写，原因必填。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.CLOSE_REOPEN + "')")
    @Log(title = "行政采购反结账", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reopen")
    public AjaxResult reopen(@PathVariable("id") Long id,
                            @RequestBody MonthCloseUpsertRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        monthCloseService.reopen(request, idempotencyKey);
        return AjaxResult.success();
    }

    /** 取消未生效批次（DRAFT / SUBMITTED / REJECTED）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.CLOSE_SUBMIT + "')")
    @Log(title = "行政采购月结批次取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestBody MonthCloseUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        monthCloseService.cancel(request, idempotencyKey);
        return AjaxResult.success();
    }
}
