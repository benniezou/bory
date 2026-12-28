package com.bory.web.controller.customer.info;

import java.util.List;
import java.util.Map;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.constant.HttpStatus;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.customer.domain.CustomerContact;
import com.bory.customer.service.ICustomerContactService;
import com.bory.web.core.audit.SensitiveDataAudit;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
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

    @Autowired
    private SensitiveDataAudit sensitiveDataAudit;

    /**
     * 查询指定客户的联系人列表（不分页：单客户联系人数量有限）
     *
     * @param unmask 1 表示返回手机号/邮箱明文，默认 0 掩码；明文另需独立权限
     *               customer:info:unmask，且每次明文查看落操作审计
     */
    @PreAuthorize("@ss.hasPermi('customer:contact:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam Long customerId,
                              @RequestParam(defaultValue = "0") int unmask)
    {
        boolean plaintext = unmask == 1;
        requireUnmaskPermission(plaintext);
        TableDataInfo table = getPlainTable(contactService.selectContactListByCustomerId(customerId, plaintext));
        if (plaintext)
        {
            sensitiveDataAudit.recordPlaintextView("客户联系人明文查看",
                    "com.bory.web.controller.customer.info.CustomerContactController.list()",
                    Map.of("customerId", customerId, "fields", List.of("mobile", "email")));
        }
        return table;
    }

    /**
     * 获取联系人详情
     *
     * @param unmask 1 表示返回手机号/邮箱明文，默认 0 掩码
     */
    @PreAuthorize("@ss.hasPermi('customer:contact:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id,
                              @RequestParam(defaultValue = "0") int unmask)
    {
        boolean plaintext = unmask == 1;
        requireUnmaskPermission(plaintext);
        CustomerContact contact = contactService.selectContactById(id, plaintext);
        if (plaintext && contact != null)
        {
            sensitiveDataAudit.recordPlaintextView("客户联系人明文查看",
                    "com.bory.web.controller.customer.info.CustomerContactController.getInfo()",
                    Map.of("contactId", id, "fields", List.of("mobile", "email")));
        }
        return success(contact);
    }

    /** 明文联系方式必须持有独立权限点；list/query 只管看档案，不授予敏感明文 */
    private void requireUnmaskPermission(boolean plaintext)
    {
        if (plaintext && !SecurityUtils.hasPermi("customer:info:unmask"))
        {
            throw new ServiceException("无客户联系人及地址敏感信息明文查看权限", HttpStatus.FORBIDDEN);
        }
    }

    /**
     * 新增联系人
     */
    @PreAuthorize("@ss.hasPermi('customer:contact:add')")
    @Log(title = "客户联系人", businessType = BusinessType.INSERT)
    @RepeatSubmit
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
    @RepeatSubmit
    @PutMapping
    public AjaxResult edit(@Validated(CustomerContact.PartialUpdate.class) @RequestBody CustomerContact contact)
    {
        return toAjax(contactService.updateContact(contact));
    }

    /**
     * 删除联系人（逻辑删除，记审计日志）
     */
    @PreAuthorize("@ss.hasPermi('customer:contact:remove')")
    @Log(title = "客户联系人", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(contactService.deleteContactByIds(ids));
    }
}
