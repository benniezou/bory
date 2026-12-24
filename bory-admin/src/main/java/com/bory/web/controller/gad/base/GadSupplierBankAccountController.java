package com.bory.web.controller.gad.base;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.gad.base.supplier.constants.SupplierPermissions;
import com.bory.gad.base.supplier.dto.SupplierBankAccountUpsertRequest;
import com.bory.gad.base.supplier.service.ISupplierBankAccountService;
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

/** GAD 供应商银行账户接口（只返回末四位掩码，不暴露密文/明文）。 */
@RestController
@RequestMapping("/gad/base/supplier/{supplierId}/bank-accounts")
public class GadSupplierBankAccountController extends BaseController {

    private final ISupplierBankAccountService bankAccountService;

    public GadSupplierBankAccountController(ISupplierBankAccountService bankAccountService) {
        this.bankAccountService = bankAccountService;
    }

    @PreAuthorize("@ss.hasPermi('" + SupplierPermissions.BANK_LIST + "')")
    @GetMapping
    public AjaxResult list(@PathVariable("supplierId") Long supplierId) {
        return AjaxResult.success(bankAccountService.list(supplierId));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplierPermissions.BANK_ADD + "')")
    @Log(title = "GAD供应商银行账户新增", businessType = BusinessType.INSERT, excludeParamNames = "bankAccountNo")
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@PathVariable("supplierId") Long supplierId,
                             @RequestBody SupplierBankAccountUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(bankAccountService.create(supplierId, request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplierPermissions.BANK_EDIT + "')")
    @Log(title = "GAD供应商银行账户修改", businessType = BusinessType.UPDATE, excludeParamNames = "bankAccountNo")
    @RepeatSubmit
    @PutMapping("/{accountId}")
    public AjaxResult update(@PathVariable("supplierId") Long supplierId,
                             @PathVariable("accountId") Long accountId,
                             @RequestBody SupplierBankAccountUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        bankAccountService.update(supplierId, accountId, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplierPermissions.BANK_REMOVE + "')")
    @Log(title = "GAD供应商银行账户删除", businessType = BusinessType.DELETE)
    @DeleteMapping("/{accountId}")
    public AjaxResult delete(@PathVariable("supplierId") Long supplierId,
                             @PathVariable("accountId") Long accountId,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        bankAccountService.delete(supplierId, accountId, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplierPermissions.BANK_DEFAULT + "')")
    @Log(title = "GAD供应商银行账户设为默认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{accountId}/default")
    public AjaxResult changeDefault(@PathVariable("supplierId") Long supplierId,
                                    @PathVariable("accountId") Long accountId,
                                    @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        bankAccountService.changeDefault(supplierId, accountId, idempotencyKey);
        return AjaxResult.success();
    }
}
