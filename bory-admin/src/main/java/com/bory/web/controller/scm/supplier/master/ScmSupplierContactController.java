package com.bory.web.controller.scm.supplier.master;

import java.util.List;
import java.util.Map;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.constant.HttpStatus;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.scm.supplier.master.dto.ScmSupplierContactDtos;
import com.bory.scm.supplier.master.service.IScmSupplierContactService;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs;
import com.bory.web.core.audit.SensitiveDataAudit;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * SCM G01 供应商联系人接口。
 */
@RestController
@RequestMapping("/scm/supplier/contact")
public class ScmSupplierContactController extends BaseController
{
    private static final String UNMASK_PERMISSION = "supplier:contact:unmask";
    private final IScmSupplierContactService contactService;
    private final SensitiveDataAudit sensitiveDataAudit;

    public ScmSupplierContactController(IScmSupplierContactService contactService,
            SensitiveDataAudit sensitiveDataAudit)
    {
        this.contactService = contactService;
        this.sensitiveDataAudit = sensitiveDataAudit;
    }

    @PreAuthorize("@ss.hasPermi('supplier:contact:list')")
    @GetMapping("/list")
    public AjaxResult list(@RequestParam Long supplierId,
            @RequestParam(defaultValue = "0") int unmask)
    {
        boolean plaintext = resolvePlaintext(unmask);
        List<ScmSupplierVOs.ContactVO> rows = contactService.listBySupplier(supplierId, plaintext);
        if (plaintext)
        {
            sensitiveDataAudit.recordPlaintextView("供应商联系人明文查看",
                    "com.bory.web.controller.scm.supplier.master.ScmSupplierContactController.list()",
                    Map.of("supplierId", supplierId,
                            "fields", List.of("contacts.mobile", "contacts.email")));
        }
        return success(rows);
    }

    @PreAuthorize("@ss.hasPermi('supplier:contact:query')")
    @GetMapping("/{contactId}")
    public AjaxResult getInfo(@PathVariable Long contactId,
            @RequestParam(defaultValue = "0") int unmask)
    {
        boolean plaintext = resolvePlaintext(unmask);
        ScmSupplierVOs.ContactVO contact = contactService.detail(contactId, plaintext);
        if (plaintext)
        {
            sensitiveDataAudit.recordPlaintextView("供应商联系人明文查看",
                    "com.bory.web.controller.scm.supplier.master.ScmSupplierContactController.getInfo()",
                    Map.of("contactId", contactId,
                            "fields", List.of("contacts.mobile", "contacts.email")));
        }
        return success(contact);
    }

    @PreAuthorize("@ss.hasPermi('supplier:contact:add')")
    @RepeatSubmit(interval = 5000, message = "联系人正在保存，请勿重复提交")
    @Log(title = "SCM供应商联系人", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ScmSupplierContactDtos.SaveRequest request)
    {
        return success(contactService.create(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:contact:edit')")
    @RepeatSubmit(interval = 5000, message = "联系人正在保存，请勿重复提交")
    @Log(title = "SCM供应商联系人", businessType = BusinessType.UPDATE)
    @PutMapping("/{contactId}")
    public AjaxResult edit(@PathVariable Long contactId,
            @Valid @RequestBody ScmSupplierContactDtos.SaveRequest request)
    {
        return success(contactService.update(contactId, request, getUserId()));
    }

    private boolean resolvePlaintext(int unmask)
    {
        boolean plaintext = unmask == 1;
        if (plaintext && !SecurityUtils.hasPermi(UNMASK_PERMISSION))
        {
            throw new ServiceException("无供应商联系人明文查看权限", HttpStatus.FORBIDDEN);
        }
        return plaintext;
    }
}
