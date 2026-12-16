package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.AcceptanceQuery;
import com.bory.gad.purchase.dto.AcceptanceUpsertRequest;
import com.bory.gad.purchase.service.AcceptanceCommandService;
import com.bory.gad.purchase.service.AcceptanceQueryService;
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
 * 行政验收接口（GAD-02.1.6 §6，矩阵 02.5.3.2.4）。
 *
 * <p>验收独立于到货：各自单号、各自状态机、各自留痕。数量等式
 * {@code 实收 = 合格 + 不合格} 与未验量上限均在服务端校验，不合格量按
 * {@code ACCEPTANCE_RETURN} 记录（不与领用退库 {@code STOCK_RETURN} 混用）。
 *
 * <p>动作端点独立（submit / review / reject / cancel），没有通用改状态入口；
 * 复核动作在服务端禁止验收人自审。
 */
@RestController
@RequestMapping("/gad/supply/acceptance")
public class SupplyAcceptanceController extends BaseController {

    private final AcceptanceQueryService queryService;

    private final AcceptanceCommandService commandService;

    public SupplyAcceptanceController(AcceptanceQueryService queryService,
                                      AcceptanceCommandService commandService) {
        this.queryService = queryService;
        this.commandService = commandService;
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ACCEPTANCE_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(AcceptanceQuery query) {
        return getDataTable(queryService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ACCEPTANCE_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ACCEPTANCE_QUERY + "')")
    @GetMapping("/{id}/actions")
    public AjaxResult actions(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.availableActions(companyId, id));
    }

    /** 可发起入库的验收单（复核通过且入库维度未完成）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ACCEPTANCE_INBOUND + "')")
    @GetMapping("/inboundable")
    public AjaxResult inboundable(@RequestParam("companyId") Long companyId,
                                  @RequestParam(value = "arrivalId", required = false) Long arrivalId,
                                  @RequestParam(value = "limit", defaultValue = "20") int limit) {
        return AjaxResult.success(queryService.inboundable(companyId, arrivalId, limit));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ACCEPTANCE_ADD + "')")
    @Log(title = "行政验收登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody AcceptanceUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(commandService.create(request, idempotencyKey));
    }

    /**
     * 草稿修改。
     *
     * <p>权限码说明：SupplyPermissions 未播种 {@code acceptance:edit}，草稿编辑属建单人动作，
     * 取最接近的 ACCEPTANCE_ADD（见交付报告）。
     */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ACCEPTANCE_ADD + "')")
    @Log(title = "行政验收修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                            @RequestBody AcceptanceUpsertRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        commandService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ACCEPTANCE_SUBMIT + "')")
    @Log(title = "行政验收提交复核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestParam("version") Integer version,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.submit(companyId, id, version, idempotencyKey);
        return AjaxResult.success();
    }

    /** 复核通过（矩阵 ACC-T04）：同事务回写到货累计量与请购已验收量。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ACCEPTANCE_REVIEW + "')")
    @Log(title = "行政验收复核通过", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/review")
    public AjaxResult review(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestParam("version") Integer version,
                            @RequestParam("comment") String comment,
                            @RequestParam(value = "reviewResult", required = false) String reviewResult,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.approve(companyId, id, version, comment, reviewResult, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ACCEPTANCE_REVIEW + "')")
    @Log(title = "行政验收驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestParam("version") Integer version,
                            @RequestParam("reason") String reason,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.reject(companyId, id, version, reason, idempotencyKey);
        return AjaxResult.success();
    }

    /** 作废草稿（已提交的验收单必须走复核，不给绕过判定的入口）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ACCEPTANCE_ADD + "')")
    @Log(title = "行政验收作废", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestParam("version") Integer version,
                            @RequestParam("reason") String reason,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.cancel(companyId, id, version, reason, idempotencyKey);
        return AjaxResult.success();
    }
}
