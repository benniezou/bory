package com.bory.web.controller.gad.base;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.base.supplier.constants.SupplierPermissions;
import com.bory.gad.base.supplier.dto.SupplierQuery;
import com.bory.gad.base.supplier.dto.SupplierStatusRequest;
import com.bory.gad.base.supplier.dto.SupplierUpsertRequest;
import com.bory.gad.base.supplier.service.ISupplierService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** GAD 行政管理独立供应商主档接口（不复用 ERP 供应商）。 */
@RestController
@RequestMapping("/gad/base/supplier")
public class GadSupplierController extends BaseController {

    private final ISupplierService supplierService;

    public GadSupplierController(ISupplierService supplierService) {
        this.supplierService = supplierService;
    }

    @PreAuthorize("@ss.hasPermi('" + SupplierPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(SupplierQuery query) {
        return getDataTable(supplierService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplierPermissions.LIST + "')")
    @GetMapping("/options")
    public AjaxResult options() {
        return AjaxResult.success(supplierService.options());
    }

    @PreAuthorize("@ss.hasPermi('" + SupplierPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id) {
        return AjaxResult.success(supplierService.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplierPermissions.ADD + "')")
    @Log(title = "GAD供应商主档新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody SupplierUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(supplierService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplierPermissions.EDIT + "')")
    @Log(title = "GAD供应商主档修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody SupplierUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        supplierService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplierPermissions.STATUS + "')")
    @Log(title = "GAD供应商主档启停", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestBody(required = false) SupplierStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        supplierService.changeStatus(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplierPermissions.REMOVE + "')")
    @Log(title = "GAD供应商主档删除", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult delete(@PathVariable("id") Long id,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        supplierService.delete(id, idempotencyKey);
        return AjaxResult.success();
    }
}
