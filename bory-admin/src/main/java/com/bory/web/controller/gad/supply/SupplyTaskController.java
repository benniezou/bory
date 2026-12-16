package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.PurchaseTaskQuery;
import com.bory.gad.purchase.dto.PurchaseTaskUpsertRequest;
import com.bory.gad.purchase.service.PurchaseTaskCommandService;
import com.bory.gad.purchase.service.PurchaseTaskQueryService;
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
 * 行政采购任务接口（GAD-02.1.4）。
 *
 * <p>状态动作各走各的端点（分派/受理/拒绝/改派/变更/复核/确认/关闭/重开/取消），
 * 不提供通用 updateStatus；写操作要求 Idempotency-Key 请求头并同事务留痕。
 */
@RestController
@RequestMapping("/gad/supply/task")
public class SupplyTaskController extends BaseController {

    private final PurchaseTaskQueryService queryService;

    private final PurchaseTaskCommandService commandService;

    public SupplyTaskController(PurchaseTaskQueryService queryService,
                                PurchaseTaskCommandService commandService) {
        this.queryService = queryService;
        this.commandService = commandService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TASK_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(PurchaseTaskQuery query) {
        return getDataTable(queryService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TASK_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TASK_QUERY + "')")
    @GetMapping("/{id}/actions")
    public AjaxResult actions(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.availableActions(companyId, id));
    }

    // ------------------------------------------------------------ 建档/编辑

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TASK_EDIT + "')")
    @Log(title = "采购任务新建", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody PurchaseTaskUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(commandService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TASK_EDIT + "')")
    @Log(title = "采购任务编辑", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody PurchaseTaskUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        commandService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TASK_EDIT + "')")
    @Log(title = "采购任务删除草稿", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult removeDraft(@PathVariable("id") Long id,
                                  @RequestParam("companyId") Long companyId,
                                  @RequestParam("version") Integer version,
                                  @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.removeDraft(companyId, id, version, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 状态动作

    /** 分派/改派执行人（改派后受理作废，需重新受理）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TASK_ASSIGN + "')")
    @Log(title = "采购任务分派", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/dispatch")
    public AjaxResult dispatch(@PathVariable("id") Long id,
                               @RequestBody PurchaseTaskUpsertRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        commandService.dispatch(request, idempotencyKey);
        return AjaxResult.success();
    }

    /** 负责人受理（复核轨 PENDING → ACCEPTED，业务轨 ASSIGNED → IN_PROGRESS，同事务双留痕）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TASK_ASSIGN + "')")
    @Log(title = "采购任务受理", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/accept")
    public AjaxResult accept(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestParam(value = "remark", required = false) String remark,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.accept(companyId, id, version, remark, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TASK_ASSIGN + "')")
    @Log(title = "采购任务拒绝", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/decline")
    public AjaxResult decline(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam("version") Integer version,
                              @RequestParam("reason") String reason,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.decline(companyId, id, version, reason, idempotencyKey);
        return AjaxResult.success();
    }

    /** 部分数量改派（不得低于已执行量；动作端点即生效通道）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TASK_ASSIGN + "')")
    @Log(title = "采购任务部分改派", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reassign")
    public AjaxResult reassign(@PathVariable("id") Long id,
                               @RequestBody PurchaseTaskUpsertRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        commandService.reassign(request, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 变更/复核

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TASK_CHANGE + "')")
    @Log(title = "采购任务变更申请", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{id}/change")
    public AjaxResult requestChange(@PathVariable("id") Long id,
                                    @RequestBody PurchaseTaskUpsertRequest request,
                                    @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        return AjaxResult.success(commandService.requestChange(request, idempotencyKey));
    }

    /** 变更复核：APPROVED 仅落复核结论，业务生效仍需改派/编辑动作端点。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TASK_CHANGE + "')")
    @Log(title = "采购任务变更复核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/change/{changeId}/review")
    public AjaxResult reviewChange(@PathVariable("changeId") Long changeId,
                                   @RequestParam("companyId") Long companyId,
                                   @RequestParam("version") Integer version,
                                   @RequestParam("approve") boolean approve,
                                   @RequestParam("opinion") String opinion,
                                   @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.reviewChange(changeId, companyId, version, approve, opinion, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TASK_CONFIRM + "')")
    @Log(title = "采购任务结果确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirmResult(@PathVariable("id") Long id,
                                    @RequestParam("companyId") Long companyId,
                                    @RequestParam("version") Integer version,
                                    @RequestParam(value = "pass", defaultValue = "true") boolean pass,
                                    @RequestParam(value = "remark", required = false) String remark,
                                    @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.confirmResult(companyId, id, version, pass, remark, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 关闭/重开/取消

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TASK_CLOSE + "')")
    @Log(title = "采购任务关闭", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/close")
    public AjaxResult close(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestParam("version") Integer version,
                            @RequestParam("reason") String reason,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.close(companyId, id, version, reason, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TASK_CLOSE + "')")
    @Log(title = "采购任务重开", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reopen")
    public AjaxResult reopen(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestParam("reason") String reason,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.reopen(companyId, id, version, reason, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.TASK_CLOSE + "')")
    @Log(title = "采购任务取消", businessType = BusinessType.UPDATE)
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
