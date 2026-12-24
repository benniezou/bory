package com.bory.web.controller.scm.supplier.bank;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.domain.SupplierBankAccount;
import com.bory.scm.supplier.service.ISupplierBankAccountService;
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
 * 供应商银行账户Controller
 * <p>
 * 提供供应商银行账户的 RESTful API 接口，包括：
 * - 按供应商查询账户列表（GET /supplier/bank/list?supplierId=，账号只出末四位）
 * - 详情查询（GET /supplier/bank/{id}，账号只出末四位）
 * - 新增（POST /supplier/bank，bankAccountNo 传账号明文，服务端加密落库）
 * - 修改（PUT /supplier/bank，bankAccountNo 留空表示沿用原账号）
 * - 设为默认（PUT /supplier/bank/changeDefault/{id}）
 * - 删除（DELETE /supplier/bank/{ids}，逻辑删除）
 * </p>
 * <p>
 * 完整账号既不出参也没有单独的解密接口：需要付款对接时由服务端内部调用
 * {@link com.bory.common.utils.security.BankAccountCipher#decrypt(byte[])}，不经过 HTTP。
 * </p>
 *
 * @author bory
 * @date 2026-11-28
 */
@RestController
@RequestMapping("/supplier/bank")
public class SupplierBankAccountController extends BaseController
{
    @Autowired
    private ISupplierBankAccountService bankAccountService;

    /**
     * 查询指定供应商的银行账户列表（不分页：单供应商账户数量有限）
     */
    @PreAuthorize("@ss.hasPermi('supplier:bank:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam Long supplierId)
    {
        return getPlainTable(bankAccountService.selectBankAccountListBySupplierId(supplierId));
    }

    /**
     * 获取银行账户详情
     */
    @PreAuthorize("@ss.hasPermi('supplier:bank:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(bankAccountService.selectBankAccountById(id));
    }

    /**
     * 新增银行账户
     */
    @PreAuthorize("@ss.hasPermi('supplier:bank:add')")
    @Log(title = "供应商银行账户", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody SupplierBankAccount account)
    {
        return toAjax(bankAccountService.insertBankAccount(account));
    }

    /**
     * 修改银行账户（支持部分字段更新，bankAccountNo 留空表示沿用原账号）
     */
    @PreAuthorize("@ss.hasPermi('supplier:bank:edit')")
    @Log(title = "供应商银行账户", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody SupplierBankAccount account)
    {
        return toAjax(bankAccountService.updateBankAccount(account));
    }

    /**
     * 设为默认结算账户
     */
    @PreAuthorize("@ss.hasPermi('supplier:bank:edit')")
    @Log(title = "供应商银行账户", businessType = BusinessType.UPDATE)
    @PutMapping("/changeDefault/{id}")
    public AjaxResult changeDefault(@PathVariable Long id)
    {
        return toAjax(bankAccountService.changeDefault(id));
    }

    /**
     * 删除银行账户（逻辑删除）
     */
    @PreAuthorize("@ss.hasPermi('supplier:bank:remove')")
    @Log(title = "供应商银行账户", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(bankAccountService.deleteBankAccountByIds(ids));
    }
}