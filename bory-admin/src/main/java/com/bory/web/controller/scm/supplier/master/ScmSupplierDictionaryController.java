package com.bory.web.controller.scm.supplier.master;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.scm.supplier.master.service.IScmSupplierContactService;
import com.bory.scm.supplier.master.service.IScmSupplierMasterService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * SCM G01 供应商基础域字典接口。
 */
@RestController
@RequestMapping("/scm/supplier/dictionary")
public class ScmSupplierDictionaryController extends BaseController
{
    private final IScmSupplierMasterService masterService;
    private final IScmSupplierContactService contactService;

    public ScmSupplierDictionaryController(IScmSupplierMasterService masterService,
            IScmSupplierContactService contactService)
    {
        this.masterService = masterService;
        this.contactService = contactService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:info:list')")
    @GetMapping("/categories")
    public AjaxResult categories(@RequestParam(required = false) String dimension,
            @RequestParam(required = false) String status)
    {
        return success(masterService.listCategories(dimension, status));
    }

    @PreAuthorize("@ss.hasPermi('supplier:contact:list')")
    @GetMapping("/contact-types")
    public AjaxResult contactTypes(@RequestParam(required = false) String status)
    {
        return success(contactService.listContactTypes(status));
    }
}
