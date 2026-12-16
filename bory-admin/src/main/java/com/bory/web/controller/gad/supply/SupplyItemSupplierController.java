package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.ItemQuotationUpsertRequest;
import com.bory.gad.purchase.dto.ItemSupplierUpsertRequest;
import com.bory.gad.purchase.service.ItemSupplierService;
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

import java.math.BigDecimal;

/**
 * 物品供应商关联与报价接口（GAD-02.1.2）。
 *
 * <p>确认/暂停/恢复权限码复用 SUPPLIER_EDIT、终止用 SUPPLIER_TERMINATE、
 * 报价动作用 SUPPLIER_QUOTATION（SupplyPermissions 无更细码，替代口径见交付报告）。
 * 报价只追加：没有改价端点，改价 = 更正端点新增记录（Q6 链仅一层），
 * 作废 = is_void 状态位（记录保留历史），确认写 gad_review_record（Q4）。
 */
@RestController
@RequestMapping("/gad/supply/item-supplier")
public class SupplyItemSupplierController extends BaseController {

    private final ItemSupplierService itemSupplierService;

    public SupplyItemSupplierController(ItemSupplierService itemSupplierService) {
        this.itemSupplierService = itemSupplierService;
    }

    // ------------------------------------------------------------ 关联

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.SUPPLIER_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam("companyId") Long companyId,
                              @RequestParam(value = "itemId", required = false) Long itemId,
                              @RequestParam(value = "status", required = false) String status,
                              @RequestParam(value = "keyword", required = false) String keyword,
                              @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                              @RequestParam(value = "pageSize", defaultValue = "10") long pageSize) {
        return getDataTable(itemSupplierService.pageLinkages(companyId, itemId, status, keyword, pageNum, pageSize));
    }

    /** 请购选供应商下拉：仅 ACTIVE 合作中（SV-E07）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.SUPPLIER_QUERY + "')")
    @GetMapping("/options")
    public AjaxResult options(@RequestParam("companyId") Long companyId,
                              @RequestParam("itemId") Long itemId) {
        return AjaxResult.success(itemSupplierService.options(companyId, itemId));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.SUPPLIER_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(itemSupplierService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.SUPPLIER_ADD + "')")
    @Log(title = "物品供应商关联建档", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ItemSupplierUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(itemSupplierService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.SUPPLIER_EDIT + "')")
    @Log(title = "物品供应商关联修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ItemSupplierUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        itemSupplierService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    /** 确认 PENDING→ACTIVE（SV-E09 确认人≠建档人，服务端校验）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.SUPPLIER_EDIT + "')")
    @Log(title = "物品供应商关联确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        itemSupplierService.confirm(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.SUPPLIER_EDIT + "')")
    @Log(title = "物品供应商关联暂停", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/suspend")
    public AjaxResult suspend(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam("reason") String reason,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        itemSupplierService.suspend(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.SUPPLIER_EDIT + "')")
    @Log(title = "物品供应商关联恢复", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/resume")
    public AjaxResult resume(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        itemSupplierService.resume(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    /** 终止（终态，SV-E08）：动作码映射 SupplyActions.CLOSE，原因必填。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.SUPPLIER_TERMINATE + "')")
    @Log(title = "物品供应商关联终止", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/terminate")
    public AjaxResult terminate(@PathVariable("id") Long id,
                                @RequestParam("companyId") Long companyId,
                                @RequestParam("reason") String reason,
                                @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        itemSupplierService.terminate(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 报价历史

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.SUPPLIER_QUOTATION + "')")
    @GetMapping("/quotation/list")
    public AjaxResult quotationList(@RequestParam("companyId") Long companyId,
                                    @RequestParam("itemId") Long itemId,
                                    @RequestParam(value = "supplierId", required = false) Long supplierId,
                                    @RequestParam(value = "limit", defaultValue = "50") int limit) {
        return AjaxResult.success(itemSupplierService.listQuotations(companyId, itemId, supplierId, limit));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.SUPPLIER_QUERY + "')")
    @GetMapping("/quotation/current")
    public AjaxResult currentQuotation(@RequestParam("companyId") Long companyId,
                                       @RequestParam("itemId") Long itemId,
                                       @RequestParam(value = "supplierId", required = false) Long supplierId) {
        return AjaxResult.success(itemSupplierService.currentQuotation(companyId, itemId, supplierId));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.SUPPLIER_QUOTATION + "')")
    @Log(title = "物品报价登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/quotation")
    public AjaxResult createQuotation(@RequestBody ItemQuotationUpsertRequest request,
                                      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(itemSupplierService.createQuotation(request, idempotencyKey));
    }

    /** 报价确认（Q4）：is_confirmed=1，审计写 gad_review_record（SUPPLY_QUOTATION）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.SUPPLIER_QUOTATION + "')")
    @Log(title = "物品报价确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/quotation/{id}/confirm")
    public AjaxResult confirmQuotation(@PathVariable("id") Long id,
                                       @RequestParam("companyId") Long companyId,
                                       @RequestParam(value = "comment", required = false) String comment,
                                       @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        itemSupplierService.confirmQuotation(companyId, id, comment, idempotencyKey);
        return AjaxResult.success();
    }

    /** 报价作废（Q5）：is_void=1 + 原因必填，记录保留在历史中，不再逻辑删除。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.SUPPLIER_QUOTATION + "')")
    @Log(title = "物品报价作废", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/quotation/{id}/void")
    public AjaxResult voidQuotation(@PathVariable("id") Long id,
                                    @RequestParam("companyId") Long companyId,
                                    @RequestParam("reason") String reason,
                                    @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        itemSupplierService.voidQuotation(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }

    /** 报价更正（Q6）：新增记录 corrected_from_id 指向原记录，原记录标记已更正；链仅一层。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.SUPPLIER_QUOTATION + "')")
    @Log(title = "物品报价更正", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/quotation/{id}/correct")
    public AjaxResult correctQuotation(@PathVariable("id") Long id,
                                       @RequestParam("companyId") Long companyId,
                                       @RequestParam("correctReason") String correctReason,
                                       @RequestBody ItemQuotationUpsertRequest request,
                                       @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(itemSupplierService.correctQuotation(companyId, id, request,
                correctReason, idempotencyKey));
    }

    /** 报价转关联：已有记录更新并回填来源，否则新建 PENDING 关联。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.SUPPLIER_QUOTATION + "')")
    @Log(title = "报价转供货关联", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/quotation/{id}/convert")
    public AjaxResult convertQuotation(@PathVariable("id") Long id,
                                       @RequestParam("companyId") Long companyId,
                                       @RequestParam(value = "itemQtyPerSupplierUnit", required = false)
                                       BigDecimal itemQtyPerSupplierUnit,
                                       @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(itemSupplierService.convertQuotation(companyId, id,
                itemQtyPerSupplierUnit, idempotencyKey));
    }
}
