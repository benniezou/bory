package com.bory.web.controller.crm;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.crm.customer.domain.CrmCustomer;
import com.bory.crm.customer.dto.CrmCustomerDtos;
import com.bory.crm.customer.service.ICrmCustomerService;
import jakarta.validation.Valid;

/**
 * CRM-01 客户管理。
 */
@RestController
@RequestMapping("/crm/customer")
public class CrmCustomerController extends BaseController
{
    private final ICrmCustomerService customerService;

    public CrmCustomerController(ICrmCustomerService customerService)
    {
        this.customerService = customerService;
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:list')")
    @GetMapping("/list")
    public TableDataInfo list(CrmCustomerDtos.Query query)
    {
        return getDataTable(customerService.page(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:list')")
    @GetMapping("/options")
    public AjaxResult options(CrmCustomerDtos.Query query)
    {
        return success(customerService.options(query));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:list')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(customerService.get(id));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:add')")
    @RepeatSubmit
    @Log(title = "客户管理", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody CrmCustomerDtos.SaveRequest request)
    {
        return success(customerService.create(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:edit')")
    @RepeatSubmit
    @Log(title = "客户管理", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public AjaxResult edit(@PathVariable Long id, @Valid @RequestBody CrmCustomerDtos.SaveRequest request)
    {
        return success(customerService.update(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:status')")
    @RepeatSubmit
    @Log(title = "客户管理-状态变更", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable Long id,
            @Valid @RequestBody CrmCustomerDtos.StatusRequest request)
    {
        return success(customerService.changeStatus(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:list')")
    @GetMapping("/{id}/contacts")
    public AjaxResult listContacts(@PathVariable Long id)
    {
        return success(customerService.listContacts(id));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:edit')")
    @RepeatSubmit
    @Log(title = "客户联系人", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/contacts")
    public AjaxResult addContact(@PathVariable Long id,
            @Valid @RequestBody CrmCustomerDtos.ContactSaveRequest request)
    {
        return success(customerService.addContact(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:edit')")
    @RepeatSubmit
    @Log(title = "客户联系人", businessType = BusinessType.UPDATE)
    @PutMapping("/contact/{contactId}")
    public AjaxResult updateContact(@PathVariable Long contactId,
            @Valid @RequestBody CrmCustomerDtos.ContactSaveRequest request)
    {
        return success(customerService.updateContact(contactId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:list')")
    @GetMapping("/{id}/addresses")
    public AjaxResult listAddresses(@PathVariable Long id)
    {
        return success(customerService.listAddresses(id));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:edit')")
    @RepeatSubmit
    @Log(title = "客户地址", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/addresses")
    public AjaxResult addAddress(@PathVariable Long id,
            @Valid @RequestBody CrmCustomerDtos.AddressSaveRequest request)
    {
        return success(customerService.addAddress(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:customer:edit')")
    @RepeatSubmit
    @Log(title = "客户地址", businessType = BusinessType.UPDATE)
    @PutMapping("/address/{addressId}")
    public AjaxResult updateAddress(@PathVariable Long addressId,
            @Valid @RequestBody CrmCustomerDtos.AddressSaveRequest request)
    {
        return success(customerService.updateAddress(addressId, request, getUserId()));
    }
}
