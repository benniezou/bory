package com.bory.web.controller.customer.info;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.customer.domain.CustomerBank;
import com.bory.customer.service.ICustomerBankService;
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
 * 客户银行账户Controller
 * <p>
 * 提供客户银行账户的 RESTful API 接口，包括：
 * - 按客户查询账户列表（GET /customer/bank/list?customerId=，账号只出末四位）
 * - 详情查询（GET /customer/bank/{id}，账号只出末四位）
 * - 新增（POST /customer/bank，bankAccountNo 传账号明文，服务端加密落库）
 * - 修改（PUT /customer/bank，bankAccountNo 留空表示沿用原账号）
 * - 设为默认（PUT /customer/bank/changeDefault/{id}）
 * - 删除（DELETE /customer/bank/{ids}，逻辑删除）
 * </p>
 * <p>
 * 账号密文与 HMAC 指纹不出参，也没有解密接口：需要付款对接时由服务端内部调用
 * {@link com.bory.common.utils.security.BankAccountCipher#decrypt(byte[])}，不经过 HTTP。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@RestController
@RequestMapping("/customer/bank")
public class CustomerBankController extends BaseController
{
    @Autowired
    private ICustomerBankService bankService;

    /**
     * 查询指定客户的银行账户列表（不分页：单客户账户数量有限，默认账户在前）
     */
    @PreAuthorize("@ss.hasPermi('customer:bank:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam Long customerId)
    {
        return getPlainTable(bankService.selectBankListByCustomerId(customerId));
    }

    /**
     * 获取银行账户详情（账号只出末四位）
     */
    @PreAuthorize("@ss.hasPermi('customer:bank:list')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(bankService.selectBankById(id));
    }

    /**
     * 新增银行账户
     */
    @PreAuthorize("@ss.hasPermi('customer:bank:add')")
    @Log(title = "客户银行账户", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult add(@Valid @RequestBody CustomerBank bank)
    {
        return toAjax(bankService.saveBank(bank));
    }

    /**
     * 修改银行账户（支持部分字段更新，bankAccountNo 留空表示沿用原账号）
     */
    @PreAuthorize("@ss.hasPermi('customer:bank:edit')")
    @Log(title = "客户银行账户", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody CustomerBank bank)
    {
        return toAjax(bankService.saveBank(bank));
    }

    /**
     * 设为默认银行账户（同客户其他账户自动降级）
     */
    @PreAuthorize("@ss.hasPermi('customer:bank:edit')")
    @Log(title = "客户银行账户", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/changeDefault/{id}")
    public AjaxResult changeDefault(@PathVariable Long id)
    {
        return toAjax(bankService.setDefaultBank(id));
    }

    /**
     * 删除银行账户（逻辑删除）
     */
    @PreAuthorize("@ss.hasPermi('customer:bank:remove')")
    @Log(title = "客户银行账户", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(bankService.deleteBankByIds(ids));
    }
}
