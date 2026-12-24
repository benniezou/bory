package com.bory.web.controller.gad.base;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.constant.HttpStatus;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.gad.base.supplier.constants.SupplierPermissions;
import com.bory.gad.base.supplier.dto.SupplierContactUpsertRequest;
import com.bory.gad.base.supplier.service.ISupplierContactService;
import com.bory.gad.base.supplier.vo.SupplierContactVO;
import com.bory.web.core.audit.SensitiveDataAudit;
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

import java.util.List;
import java.util.Map;

/** GAD 供应商联系人接口（默认脱敏，明文需独立权限并落敏感读审计）。 */
@RestController
@RequestMapping("/gad/base/supplier/{supplierId}/contacts")
public class GadSupplierContactController extends BaseController {

    private final ISupplierContactService contactService;

    private final SensitiveDataAudit sensitiveDataAudit;

    public GadSupplierContactController(ISupplierContactService contactService,
                                        SensitiveDataAudit sensitiveDataAudit) {
        this.contactService = contactService;
        this.sensitiveDataAudit = sensitiveDataAudit;
    }

    @PreAuthorize("@ss.hasPermi('" + SupplierPermissions.CONTACT_LIST + "')")
    @GetMapping
    public AjaxResult list(@PathVariable("supplierId") Long supplierId,
                           @RequestParam(value = "unmask", defaultValue = "0") int unmask) {
        boolean plaintext = unmask == 1;
        requireUnmaskPermission(plaintext);
        List<SupplierContactVO> contacts = contactService.list(supplierId, plaintext);
        if (plaintext) {
            sensitiveDataAudit.recordPlaintextView("GAD供应商联系人明文查看",
                    "com.bory.web.controller.gad.base.GadSupplierContactController.list()",
                    Map.of("supplierId", supplierId, "fields", List.of("mobile", "email")));
        }
        return AjaxResult.success(contacts);
    }

    @PreAuthorize("@ss.hasPermi('" + SupplierPermissions.CONTACT_LIST + "')")
    @GetMapping("/{contactId}")
    public AjaxResult detail(@PathVariable("supplierId") Long supplierId,
                             @PathVariable("contactId") Long contactId,
                             @RequestParam(value = "unmask", defaultValue = "0") int unmask) {
        boolean plaintext = unmask == 1;
        requireUnmaskPermission(plaintext);
        SupplierContactVO contact = contactService.detail(supplierId, contactId, plaintext);
        if (plaintext && contact != null) {
            sensitiveDataAudit.recordPlaintextView("GAD供应商联系人明文查看",
                    "com.bory.web.controller.gad.base.GadSupplierContactController.detail()",
                    Map.of("supplierId", supplierId, "contactId", contactId,
                            "fields", List.of("mobile", "email")));
        }
        return AjaxResult.success(contact);
    }

    @PreAuthorize("@ss.hasPermi('" + SupplierPermissions.CONTACT_ADD + "')")
    @Log(title = "GAD供应商联系人新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@PathVariable("supplierId") Long supplierId,
                             @RequestBody SupplierContactUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(contactService.create(supplierId, request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplierPermissions.CONTACT_EDIT + "')")
    @Log(title = "GAD供应商联系人修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{contactId}")
    public AjaxResult update(@PathVariable("supplierId") Long supplierId,
                             @PathVariable("contactId") Long contactId,
                             @RequestBody SupplierContactUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        contactService.update(supplierId, contactId, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplierPermissions.CONTACT_REMOVE + "')")
    @Log(title = "GAD供应商联系人删除", businessType = BusinessType.DELETE)
    @DeleteMapping("/{contactId}")
    public AjaxResult delete(@PathVariable("supplierId") Long supplierId,
                             @PathVariable("contactId") Long contactId,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        contactService.delete(supplierId, contactId, idempotencyKey);
        return AjaxResult.success();
    }

    private void requireUnmaskPermission(boolean plaintext) {
        if (plaintext && !SecurityUtils.hasPermi(SupplierPermissions.CONTACT_UNMASK)) {
            throw new ServiceException("无GAD供应商联系人联系方式明文查看权限", HttpStatus.FORBIDDEN);
        }
    }
}
