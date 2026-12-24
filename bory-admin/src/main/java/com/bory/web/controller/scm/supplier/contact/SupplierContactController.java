package com.bory.web.controller.scm.supplier.contact;

import java.util.List;
import java.util.Map;

import com.bory.common.annotation.Log;
import com.bory.common.constant.HttpStatus;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.scm.supplier.domain.SupplierContact;
import com.bory.scm.supplier.service.ISupplierContactService;
import com.bory.web.core.audit.SensitiveDataAudit;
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

    @Autowired
    private SensitiveDataAudit sensitiveDataAudit;

    /**
     * 查询指定供应商的联系人列表（不分页：单供应商联系人数量有限）
     *
     * @param unmask 1 表示返回手机号/邮箱明文，默认 0 掩码；明文另需独立权限
     *               supplier:contact:unmask，且每次明文查看落操作审计
     */
    @PreAuthorize("@ss.hasPermi('supplier:contact:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam Long supplierId,
                              @RequestParam(defaultValue = "0") int unmask)
    {
        boolean plaintext = unmask == 1;
        requireUnmaskPermission(plaintext);
        TableDataInfo table = getPlainTable(contactService.selectContactListBySupplierId(supplierId, plaintext));
        if (plaintext)
        {
            sensitiveDataAudit.recordPlaintextView("供应商联系人明文查看",
                    "com.bory.web.controller.scm.supplier.SupplierContactController.list()",
                    Map.of("supplierId", supplierId, "fields", List.of("mobile", "email")));
        }
        return table;
    }

    /**
     * 获取联系人详情
     *
     * @param unmask 1 表示返回手机号/邮箱明文，默认 0 掩码
     */
    @PreAuthorize("@ss.hasPermi('supplier:contact:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id,
                              @RequestParam(defaultValue = "0") int unmask)
    {
        boolean plaintext = unmask == 1;
        requireUnmaskPermission(plaintext);
        SupplierContact contact = contactService.selectContactById(id, plaintext);
        if (plaintext && contact != null)
        {
            sensitiveDataAudit.recordPlaintextView("供应商联系人明文查看",
                    "com.bory.web.controller.scm.supplier.SupplierContactController.getInfo()",
                    Map.of("contactId", id, "fields", List.of("mobile", "email")));
        }
        return success(contact);
    }

    /** 明文联系方式必须持有独立权限点；list/query 只管看档案，不授予敏感明文 */
    private void requireUnmaskPermission(boolean plaintext)
    {
        if (plaintext && !SecurityUtils.hasPermi("supplier:contact:unmask"))
        {
            throw new ServiceException("无供应商联系人联系方式明文查看权限", HttpStatus.FORBIDDEN);
        }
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