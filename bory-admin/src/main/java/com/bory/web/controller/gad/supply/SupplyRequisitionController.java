package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.RequisitionQuery;
import com.bory.gad.purchase.dto.RequisitionUpsertRequest;
import com.bory.gad.purchase.service.RequisitionCommandService;
import com.bory.gad.purchase.service.RequisitionQueryService;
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
 * 行政采购申请（请购）接口（GAD-02.1.3）。
 *
 * <p>草稿保存、提交、撤回、审核通过/驳回、变更、取消、关闭各走各的端点，
 * 没有通用 updateStatus：每次流转同事务写双维状态日志与审核留痕。
 * 写操作要求 Idempotency-Key 请求头；companyId 一律必传且服务端只做收窄。
 */
@RestController
@RequestMapping("/gad/supply/requisition")
public class SupplyRequisitionController extends BaseController {

    private final RequisitionQueryService queryService;

    private final RequisitionCommandService commandService;

    public SupplyRequisitionController(RequisitionQueryService queryService,
                                       RequisitionCommandService commandService) {
        this.queryService = queryService;
        this.commandService = commandService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REQUISITION_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(RequisitionQuery query) {
        return getDataTable(queryService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REQUISITION_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REQUISITION_QUERY + "')")
    @GetMapping("/{id}/actions")
    public AjaxResult actions(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.availableActions(companyId, id));
    }

    /** 变更留痕列表（02.1.3 §6）：含前后 JSON 快照，倒序。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REQUISITION_QUERY + "')")
    @GetMapping("/{id}/changes")
    public AjaxResult changes(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.changes(companyId, id));
    }

    // ------------------------------------------------------------ 草稿

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REQUISITION_ADD + "')")
    @Log(title = "行政请购新建", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody RequisitionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(commandService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REQUISITION_EDIT + "')")
    @Log(title = "行政请购草稿保存", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody RequisitionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        commandService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 审核动作

    /** 提交闸门：明细物品非全部 ACTIVE（含待确认）整单拒绝并列出行号与物品名。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REQUISITION_SUBMIT + "')")
    @Log(title = "行政请购提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.submit(companyId, id, version, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REQUISITION_WITHDRAW + "')")
    @Log(title = "行政请购撤回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/withdraw")
    public AjaxResult withdraw(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestParam("version") Integer version,
                               @RequestParam(value = "reason", required = false) String reason,
                               @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.withdraw(companyId, id, version, reason, idempotencyKey);
        return AjaxResult.success();
    }

    /** 审核通过（批准量=请购量，C-189 砍量口径未定；审核人≠提交人）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REQUISITION_REVIEW + "')")
    @Log(title = "行政请购审核通过", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/approve")
    public AjaxResult approve(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam("version") Integer version,
                              @RequestParam(value = "comment", required = false) String comment,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.approve(companyId, id, version, comment, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REQUISITION_REVIEW + "')")
    @Log(title = "行政请购驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestParam("comment") String comment,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.reject(companyId, id, version, comment, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 变更 / 取消 / 关闭

    /** 变更：changeType BASIC 不返审、DEMAND/COST 返审；change_count 累加并留痕。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REQUISITION_CHANGE + "')")
    @Log(title = "行政请购变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/change")
    public AjaxResult change(@PathVariable("id") Long id,
                             @RequestBody RequisitionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        commandService.change(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REQUISITION_CANCEL + "')")
    @Log(title = "行政请购取消", businessType = BusinessType.UPDATE)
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

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REQUISITION_CLOSE + "')")
    @Log(title = "行政请购关闭", businessType = BusinessType.UPDATE)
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
}
