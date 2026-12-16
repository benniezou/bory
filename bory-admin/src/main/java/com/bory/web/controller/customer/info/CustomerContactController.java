package com.bory.web.controller.customer.info;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.customer.domain.CustomerContact;
import com.bory.customer.service.ICustomerContactService;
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
 * 客户联系人Controller
 * <p>
 * 提供客户联系人的 RESTful API 接口，包括：
 * - 按客户查询联系人列表（GET /customer/contact/list?customerId=）
 * - 详情查询（GET /customer/contact/{id}）
 * - 新增（POST /customer/contact，设为首要联系人时自动降级其他联系人）
 * - 修改（PUT /customer/contact，归属客户不可变更）
 * - 删除（DELETE /customer/contact/{ids}，逻辑删除）
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@RestController
@RequestMapping("/customer/contact")
public class CustomerContactController extends BaseController
{
    @Autowired
    private ICustomerContactService contactService;

    /**
     * 查询指定客户的联系人列表（不分页：单客户联系人数量有限）
     */
    @PreAuthorize("@ss.hasPermi('customer:contact:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam Long customerId)
    {
        return getPlainTable(contactService.selectContactListByCustomerId(customerId));
    }

    /**
     * 获取联系人详情
     */
    @PreAuthorize("@ss.hasPermi('customer:contact:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(contactService.selectContactById(id));
    }

    /**
     * 新增联系人
     */
    @PreAuthorize("@ss.hasPermi('customer:contact:add')")
    @Log(title = "客户联系人", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody CustomerContact contact)
    {
        return toAjax(contactService.insertContact(contact));
    }

    /**
     * 修改联系人（支持部分字段更新，未提交字段保持原值）
     */
    @PreAuthorize("@ss.hasPermi('customer:contact:edit')")
    @Log(title = "客户联系人", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody CustomerContact contact)
    {
        return toAjax(contactService.updateContact(contact));
    }

    /**
     * 删除联系人（逻辑删除，记审计日志）
     */
    @PreAuthorize("@ss.hasPermi('customer:contact:remove')")
    @Log(title = "客户联系人", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(contactService.deleteContactByIds(ids));
    }
}
