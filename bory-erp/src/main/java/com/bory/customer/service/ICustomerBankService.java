package com.bory.customer.service;

import java.util.List;

import com.bory.customer.domain.CustomerBank;

/**
 * 客户银行账户Service接口
 * <p>
 * 账号明文只在保存接口出现，落库前由 BankAccountCipher 加密并计算末四位与 HMAC 指纹；
 * 出参只暴露末四位，不提供解密接口。同一客户最多一个默认账户（生成列兜底）。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public interface ICustomerBankService
{
    /**
     * 查询指定客户下的银行账户（默认账户在前）
     */
    List<CustomerBank> selectBankListByCustomerId(Long customerId);

    /**
     * 根据ID查询银行账户（账号只出末四位）
     *
     * @param id 账户主键ID
     * @return 账户信息，不存在或已删除时返回 null
     */
    CustomerBank selectBankById(Long id);

    /**
     * 新增或修改银行账户：账号留空表示沿用原账号（修改场景）
     *
     * @param bank 账户信息
     * @return 受影响的行数
     */
    int saveBank(CustomerBank bank);

    /**
     * 批量删除银行账户（逻辑删除）
     */
    int deleteBankByIds(Long[] ids);

    /**
     * 设为默认账户：同客户其他账户自动降级
     */
    int setDefaultBank(Long id);
}
