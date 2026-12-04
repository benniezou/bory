package com.bory.web.controller.supplier;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.supplier.domain.SupplierContact;
import com.bory.supplier.service.ISupplierContactService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 供应商联系人Controller
 * <p>
 * 提供供应商联系人的 RESTful API 接口，包括：
 * - 按供应商查询联系人列表（GET /supplier/contact/list?supplierId=）
 * - 详情查询（GET /supplier/contact/{id}）
 * - 新增（POST /supplier/contact，设为主要联系人时自动降级其他联系人）
 * - 修改（PUT /supplier/contact，归属供应商不可变更）
 * - 删除（DELETE /supplier/contact/{ids}，逻辑删除）
 * </p>
 *
 * @author bory
 * @date 2026-11-28
 */
@RestController
@RequestMapping("/supplier/contact")
public class SupplierContactController extends BaseController
{
    @Autowired
    private ISupplierContactService contactService;

    /**
     * 查询指定供应商的联系人列表（不分页：单供应商联系人数量有限）
     */
    @PreAuthorize("@ss.hasPermi('supplier:contact:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam Long supplierId)
    {
        return getPlainTable(contactService.selectContactListBySupplierId(supplierId));
    }

    /**
     * 获取联系人详情
     */
    @PreAuthorize("@ss.hasPermi('supplier:contact:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(contactService.selectContactById(id));
    }

    /**
     * 新增联系人
     */
    @PreAuthorize("@ss.hasPermi('supplier:contact:add')")
    @Log(title = "供应商联系人", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody SupplierContact contact)
    {
        return toAjax(contactService.insertContact(contact));
    }

    /**
     * 修改联系人（支持部分字段更新，未提交字段保持原值）
     */
    @PreAuthorize("@ss.hasPermi('supplier:contact:edit')")
    @Log(title = "供应商联系人", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody SupplierContact contact)
    {
        return toAjax(contactService.updateContact(contact));
    }

    /**
     * 删除联系人（逻辑删除）
     */
    @PreAuthorize("@ss.hasPermi('supplier:contact:remove')")
    @Log(title = "供应商联系人", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(contactService.deleteContactByIds(ids));
    }
}