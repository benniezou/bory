package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.ItemQuery;
import com.bory.gad.purchase.dto.ItemUpsertRequest;
import com.bory.gad.purchase.service.ItemCommandService;
import com.bory.gad.purchase.service.ItemQueryService;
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
 * 行政物品档案接口（GAD-02.1.1）。
 *
 * <p>状态动作各走各的端点，不提供通用 updateStatus：状态由业务动作触发并同事务留痕。
 * 写操作要求 Idempotency-Key 请求头，重复提交由服务端幂等表拦截。
 */
@RestController
@RequestMapping("/gad/supply/item")
public class SupplyItemController extends BaseController {

    private final ItemQueryService queryService;

    private final ItemCommandService commandService;

    public SupplyItemController(ItemQueryService queryService, ItemCommandService commandService) {
        this.queryService = queryService;
        this.commandService = commandService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ITEM_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ItemQuery query) {
        return getDataTable(queryService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ITEM_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.detail(companyId, id));
    }

    /** 请购选物品的下拉：默认只出 ACTIVE，待确认项仅来源单据草稿可见（§7）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ITEM_QUERY + "')")
    @GetMapping("/options")
    public AjaxResult options(@RequestParam("companyId") Long companyId,
                              @RequestParam(value = "categoryId", required = false) Long categoryId,
                              @RequestParam(value = "keyword", required = false) String keyword,
                              @RequestParam(value = "includePending", defaultValue = "false") boolean includePending,
                              @RequestParam(value = "limit", defaultValue = "50") int limit) {
        return AjaxResult.success(queryService.options(companyId, categoryId, keyword, includePending, limit));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ITEM_QUERY + "')")
    @GetMapping("/{id}/actions")
    public AjaxResult actions(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.availableActions(companyId, id));
    }

    // ------------------------------------------------------------ 建档

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ITEM_ADD + "')")
    @Log(title = "行政物品建档", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ItemUpsertRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(commandService.create(request, idempotencyKey));
    }

    /** 采购页快速新增（入口 B）：判重命中返回已有物品，供前端回填选中。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REQUISITION_ADD + "')")
    @Log(title = "行政物品快速新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/quick-add")
    public AjaxResult quickAdd(@RequestBody ItemUpsertRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(commandService.quickAdd(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ITEM_EDIT + "')")
    @Log(title = "行政物品修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ItemUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        commandService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 状态动作

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ITEM_SUBMIT + "')")
    @Log(title = "行政物品提交确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestParam("version") Integer version,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.submit(companyId, id, version, idempotencyKey);
        return AjaxResult.success();
    }

    /** 确认（F6：确认人不得是新增人，服务端校验）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ITEM_CONFIRM + "')")
    @Log(title = "行政物品确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestParam(value = "remark", required = false) String remark,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.confirm(companyId, id, version, remark, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ITEM_CONFIRM + "')")
    @Log(title = "行政物品驳回", businessType = BusinessType.UPDATE)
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

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ITEM_SUSPEND + "')")
    @Log(title = "行政物品暂停", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/suspend")
    public AjaxResult suspend(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestParam("reason") String reason,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.suspend(companyId, id, version, reason, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ITEM_SUSPEND + "')")
    @Log(title = "行政物品恢复", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/resume")
    public AjaxResult resume(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestParam("version") Integer version,
                            @RequestParam(value = "reason", required = false) String reason,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.resume(companyId, id, version, reason, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ITEM_CLOSE + "')")
    @Log(title = "行政物品关闭", businessType = BusinessType.UPDATE)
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

    /** 删除仅对草稿开放；编码作废保留，不回流流水池（F3）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ITEM_REMOVE + "')")
    @Log(title = "行政物品删除", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestParam("version") Integer version,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        commandService.remove(companyId, id, version, idempotencyKey);
        return AjaxResult.success();
    }
}
