package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.StockIssueQuery;
import com.bory.gad.purchase.dto.StockIssueUpsertRequest;
import com.bory.gad.purchase.service.StockIssueService;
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

/**
 * 库存领用出库接口（GAD-02.2.2）。
 *
 * <p>状态动作各走各的端点（提交/审批/驳回/发放/取消），不提供通用 updateStatus；
 * 写操作要求 Idempotency-Key 请求头，发放过账单事务落库存。
 */
@RestController
@RequestMapping("/gad/supply/stock/issue")
public class SupplyIssueController extends BaseController {

    private final StockIssueService issueService;

    public SupplyIssueController(StockIssueService issueService) {
        this.issueService = issueService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(StockIssueQuery query) {
        return getDataTable(issueService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(issueService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_QUERY + "')")
    @GetMapping("/{id}/actions")
    public AjaxResult actions(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(issueService.availableActions(companyId, id));
    }

    // ------------------------------------------------------------ 单据维护

    /** 库管员制单（F2 权限口径：创建/提交用 STOCK_ISSUE）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_ISSUE + "')")
    @Log(title = "行政领用单新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody StockIssueUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(issueService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_ISSUE + "')")
    @Log(title = "行政领用单修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody StockIssueUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        issueService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 状态动作

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_ISSUE + "')")
    @Log(title = "行政领用单提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        issueService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    /** 审批通过（审核人 ≠ 提交人，服务端校验）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_CONFIRM + "')")
    @Log(title = "行政领用单审批", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/approve")
    public AjaxResult approve(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam(value = "comment", required = false) String comment,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        issueService.approve(companyId, id, comment, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_CONFIRM + "')")
    @Log(title = "行政领用单驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("reason") String reason,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        issueService.reject(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }

    /** 发放过账（确认人 ≠ 提交人）：余额扣减 + 每行流水，单事务。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_CONFIRM + "')")
    @Log(title = "行政领用发放过账", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/issue")
    public AjaxResult issue(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        issueService.issue(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    /** ISSUED 后不可取消（ISSUE-X07），退回走退库单。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_CONFIRM + "')")
    @Log(title = "行政领用单取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("reason") String reason,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        issueService.cancel(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.STOCK_ISSUE + "')")
    @Log(title = "行政领用单删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        issueService.remove(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }
}
