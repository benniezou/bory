package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.ArrivalQuery;
import com.bory.gad.purchase.dto.ArrivalUpsertRequest;
import com.bory.gad.purchase.service.ArrivalCommandService;
import com.bory.gad.purchase.service.ArrivalQueryService;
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
 * 行政到货登记接口（GAD-02.1.6）。
 *
 * <p>到货与验收是两条独立事实：本控制器只登记实到量与凭证，不产生库存动作，
 * 也不提供通用改状态接口——状态推进由验收侧回写触发。
 * 写操作要求 {@code Idempotency-Key} 请求头，重复提交由服务端幂等表拦截。
 */
@RestController
@RequestMapping("/gad/supply/arrival")
public class SupplyArrivalController extends BaseController {

    private final ArrivalQueryService queryService;

    private final ArrivalCommandService commandService;

    public SupplyArrivalController(ArrivalQueryService queryService, ArrivalCommandService commandService) {
        this.queryService = queryService;
        this.commandService = commandService;
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ARRIVAL_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ArrivalQuery query) {
        return getDataTable(queryService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ARRIVAL_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ARRIVAL_QUERY + "')")
    @GetMapping("/{id}/actions")
    public AjaxResult actions(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.availableActions(companyId, id));
    }

    /** 验收录入候选：仍有未验量的到货登记（含明细，供前端带出上限）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ARRIVAL_LIST + "')")
    @GetMapping("/acceptance-candidates")
    public AjaxResult acceptanceCandidates(@RequestParam("companyId") Long companyId,
                                           @RequestParam(value = "taskId", required = false) Long taskId,
                                           @RequestParam(value = "limit", defaultValue = "20") int limit) {
        return AjaxResult.success(queryService.acceptanceCandidates(companyId, taskId, limit));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ARRIVAL_ADD + "')")
    @Log(title = "行政到货登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ArrivalUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(commandService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ARRIVAL_EDIT + "')")
    @Log(title = "行政到货登记修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ArrivalUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        commandService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    /** 作废：仅未进入验收的登记可作废，原因必填。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ARRIVAL_CANCEL + "')")
    @Log(title = "行政到货登记作废", businessType = BusinessType.UPDATE)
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
