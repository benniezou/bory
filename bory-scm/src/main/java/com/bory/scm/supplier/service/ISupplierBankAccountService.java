package com.bory.scm.supplier.service;

import java.util.List;

import com.bory.scm.supplier.domain.SupplierBankAccount;

/**
 * 供应商银行账户Service接口
 * <p>
 * 账号明文只在写入时经过本服务，落库只有 AES-256-GCM 密文、末四位与 HMAC 指纹；
 * 查询出参永远不含完整账号。同一供应商只允许一个「启用的默认结算账户」。
 * </p>
 *
 * @author bory
 * @date 2026-11-28
 */
public interface ISupplierBankAccountService
{
    /**
     * 查询指定供应商的银行账户列表（默认账户排前，账号只出末四位）
     *
     * @param supplierId 供应商主键ID
     * @return 银行账户集合
     */
    List<SupplierBankAccount> selectBankAccountListBySupplierId(Long supplierId);

    /**
     * 根据ID查询银行账户（账号只出末四位）
     *
     * @param id 银行账户主键ID
     * @return 银行账户信息，不存在或已删除时返回 null
     */
    SupplierBankAccount selectBankAccountById(Long id);

    /**
     * 新增银行账户：账号明文加密后落库，明文不持久化
     *
     * @param account 银行账户信息（bankAccountNo 为账号明文，必填）
     * @return 受影响的行数
     */
    int insertBankAccount(SupplierBankAccount account);

    /**
     * 修改银行账户：bankAccountNo 留空表示沿用原账号
     *
     * @param account 银行账户信息
     * @return 受影响的行数
     */
    int updateBankAccount(SupplierBankAccount account);

    /**
     * 批量删除银行账户（逻辑删除）
     *
     * @param ids 需要删除的银行账户主键ID数组
     * @return 受影响的行数
     */
    int deleteBankAccountByIds(Long[] ids);

    /**
     * 把指定账户设为该供应商的默认结算账户（自动取消其他账户的默认标记）
     *
     * @param id 银行账户主键ID
     * @return 受影响的行数
     */
    int changeDefault(Long id);
}