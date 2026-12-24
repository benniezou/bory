package com.bory.scm.supplier.service.impl;

import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.UpdateFieldUtils;
import com.bory.scm.supplier.domain.SupplierBankAccount;
import com.bory.scm.supplier.mapper.SupplierBankAccountMapper;
import com.bory.scm.supplier.mapper.SupplierMapper;
import com.bory.scm.supplier.service.ISupplierBankAccountService;
import com.bory.common.utils.security.BankAccountCipher;

/**
 * 供应商银行账户Service业务层处理
 * <p>
 * 账号明文只在写接口出现，落库前由 {@link BankAccountCipher} 加密并计算末四位与 HMAC 指纹；
 * 查询出参只暴露末四位（密文与指纹字段标了 @JsonIgnore）。
 * 「每个供应商最多一个启用的默认结算账户」与主要联系人同构：服务层先降级其他默认账户，
 * 库端 uk_bank_default（active_default_supplier_id）兜底并发。停用的账户不能设为默认账户。
 * </p>
 *
 * @author bory
 * @date 2026-11-28
 */
@Service
public class SupplierBankAccountServiceImpl implements ISupplierBankAccountService
{
    /** 状态/标记：启用 */
    private static final String STATUS_ENABLED = "0";
    private static final String STATUS_DISABLED = "1";

    /** 是否标记：是 */
    private static final Integer FLAG_YES = 1;

    /** 是否标记：否 */
    private static final Integer FLAG_NO = 0;

    /** 默认币种 */
    private static final String DEFAULT_CURRENCY = "CNY";

    @Autowired
    private SupplierBankAccountMapper bankAccountMapper;

    @Autowired
    private SupplierMapper supplierMapper;

    @Autowired
    private BankAccountCipher bankAccountCipher;

    @Override
    public List<SupplierBankAccount> selectBankAccountListBySupplierId(Long supplierId)
    {
        requireSupplierId(supplierId);
        return bankAccountMapper.selectList(new LambdaQueryWrapper<SupplierBankAccount>()
                .eq(SupplierBankAccount::getSupplierId, supplierId)
                .orderByDesc(SupplierBankAccount::getIsDefault)
                .orderByAsc(SupplierBankAccount::getGmtCreate));
    }

    @Override
    public SupplierBankAccount selectBankAccountById(Long id)
    {
        return bankAccountMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertBankAccount(SupplierBankAccount account)
    {
        requireSupplierId(account.getSupplierId());
        if (supplierMapper.selectById(account.getSupplierId()) == null)
        {
            throw new ServiceException("供应商不存在或已删除");
        }
        String accountNo = bankAccountCipher.normalize(account.getBankAccountNo());
        if (StringUtils.isEmpty(accountNo))
        {
            throw new ServiceException("银行账号不能为空");
        }
        account.setId(null);
        account.setDeleted(null);
        normalizeBaseFields(account);
        account.setCurrency(StringUtils.isEmpty(account.getCurrency())
                ? DEFAULT_CURRENCY : account.getCurrency().trim().toUpperCase());
        account.setAccountStatus(StringUtils.isEmpty(account.getAccountStatus())
                ? STATUS_ENABLED : account.getAccountStatus());
        account.setIsDefault(account.getIsDefault() == null ? FLAG_NO : account.getIsDefault());

        String hash = bankAccountCipher.hash(accountNo);
        checkAccountNoUnique(account.getSupplierId(), hash, null);
        if (FLAG_YES.equals(account.getIsDefault()))
        {
            if (!STATUS_ENABLED.equals(account.getAccountStatus()))
            {
                throw new ServiceException("停用的账户不能设为默认结算账户");
            }
            clearDefault(account.getSupplierId(), null);
        }
        account.setBankAccountCiphertext(bankAccountCipher.encrypt(accountNo));
        account.setBankAccountLast4(bankAccountCipher.last4(accountNo));
        account.setBankAccountHash(hash);
        fillCreateAudit(account);
        try
        {
            return bankAccountMapper.insert(account);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该供应商已存在默认结算账户，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateBankAccount(SupplierBankAccount account)
    {
        if (account.getId() == null)
        {
            throw new ServiceException("银行账户ID不能为空");
        }
        SupplierBankAccount existing = bankAccountMapper.selectById(account.getId());
        if (existing == null)
        {
            throw new ServiceException("银行账户不存在或已删除");
        }
        // 归属供应商不允许通过修改接口变更
        account.setSupplierId(existing.getSupplierId());
        account.setDeleted(null);
        // 部分字段更新：显式提交空名称视为非法，未提交（null）则保持原值
        if (account.getAccountName() != null && StringUtils.isBlank(account.getAccountName()))
        {
            throw new ServiceException("银行账户名称不能为空");
        }
        if (account.getBankName() != null && StringUtils.isBlank(account.getBankName()))
        {
            throw new ServiceException("开户银行名称不能为空");
        }
        // 空串 = 显式清空：必须在 normalizeBaseFields 把空串吞成 null 之前记下来（DEF-019）
        boolean clearRemark = UpdateFieldUtils.isClearIntent(account.getRemark());
        normalizeBaseFields(account);
        if (account.getAccountStatus() != null
                && !STATUS_ENABLED.equals(account.getAccountStatus()) && !STATUS_DISABLED.equals(account.getAccountStatus()))
        {
            throw new ServiceException("账户状态只能是0（启用）或1（停用）");
        }
        // 末四位与指纹只能由服务层根据明文重算，不接受请求体直接回写
        account.setBankAccountCiphertext(null);
        account.setBankAccountLast4(null);
        account.setBankAccountHash(null);

        String accountNo = bankAccountCipher.normalize(account.getBankAccountNo());
        if (StringUtils.isNotEmpty(accountNo))
        {
            String hash = bankAccountCipher.hash(accountNo);
            checkAccountNoUnique(existing.getSupplierId(), hash, account.getId());
            account.setBankAccountCiphertext(bankAccountCipher.encrypt(accountNo));
            account.setBankAccountLast4(bankAccountCipher.last4(accountNo));
            account.setBankAccountHash(hash);
        }

        // 未提交的字段以库中原值为准，避免「只改默认标记」时误判状态
        String effectiveStatus = account.getAccountStatus() != null
                ? account.getAccountStatus() : existing.getAccountStatus();
        if (FLAG_YES.equals(account.getIsDefault()))
        {
            if (!STATUS_ENABLED.equals(effectiveStatus))
            {
                throw new ServiceException("停用的账户不能设为默认结算账户");
            }
            clearDefault(existing.getSupplierId(), account.getId());
        }
        fillUpdateAudit(account);
        try
        {
            int rows = bankAccountMapper.updateById(account);
            // 版本不一致会更新 0 行。必须先判再补置空，否则表头没写进去、remark 却被清了（DEF-005）
            OptimisticLockUtils.checkUpdated(rows, "供应商银行账户");
            if (clearRemark)
            {
                // updateById 跳过 null 字段，清空意图得单独落一条 SET remark = NULL（DEF-019）
                bankAccountMapper.update(null, Wrappers.<SupplierBankAccount>lambdaUpdate()
                        .set(SupplierBankAccount::getRemark, null)
                        .eq(SupplierBankAccount::getId, account.getId()));
            }
            return rows;
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该供应商已存在默认结算账户，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteBankAccountByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            return 0;
        }
        return bankAccountMapper.deleteByIds(List.of(ids));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int changeDefault(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("银行账户ID不能为空");
        }
        SupplierBankAccount existing = bankAccountMapper.selectById(id);
        if (existing == null)
        {
            throw new ServiceException("银行账户不存在或已删除");
        }
        if (!STATUS_ENABLED.equals(existing.getAccountStatus()))
        {
            throw new ServiceException("停用的账户不能设为默认结算账户");
        }
        clearDefault(existing.getSupplierId(), id);
        SupplierBankAccount update = new SupplierBankAccount();
        update.setId(id);
        update.setIsDefault(FLAG_YES);
        fillUpdateAudit(update);
        try
        {
            return bankAccountMapper.updateById(update);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该供应商已存在默认结算账户，请刷新后重试");
        }
    }

    private void normalizeBaseFields(SupplierBankAccount account)
    {
        account.setAccountName(StringUtils.trimToNull(account.getAccountName()));
        account.setBankName(StringUtils.trimToNull(account.getBankName()));
        account.setBankBranch(StringUtils.trimToNull(account.getBankBranch()));
        account.setBankCode(StringUtils.trimToNull(account.getBankCode()));
        account.setRemark(StringUtils.trimToNull(account.getRemark()));
    }

    /**
     * 同一供应商下账号指纹唯一（含停用账户，逻辑删除的账户会被 @TableLogic 自动排除）。
     * idx_bank_hash 不是唯一索引，重复校验只能落在服务层 + 事务里。
     */
    private void checkAccountNoUnique(Long supplierId, String hash, Long excludeId)
    {
        Long count = bankAccountMapper.selectCount(new LambdaQueryWrapper<SupplierBankAccount>()
                .eq(SupplierBankAccount::getSupplierId, supplierId)
                .eq(SupplierBankAccount::getBankAccountHash, hash)
                .ne(excludeId != null, SupplierBankAccount::getId, excludeId));
        if (count != null && count > 0)
        {
            throw new ServiceException("该供应商下已存在相同银行账号");
        }
    }

    /** 取消该供应商其他默认账户；excludeId 用于修改场景排除自己 */
    private void clearDefault(Long supplierId, Long excludeId)
    {
        SupplierBankAccount update = new SupplierBankAccount();
        update.setIsDefault(FLAG_NO);
        fillUpdateAudit(update);
        bankAccountMapper.update(update, new LambdaUpdateWrapper<SupplierBankAccount>()
                .eq(SupplierBankAccount::getSupplierId, supplierId)
                .eq(SupplierBankAccount::getIsDefault, FLAG_YES)
                .ne(excludeId != null, SupplierBankAccount::getId, excludeId));
    }

    private void requireSupplierId(Long supplierId)
    {
        if (supplierId == null)
        {
            throw new ServiceException("供应商ID不能为空");
        }
    }

    private void fillCreateAudit(SupplierBankAccount account)
    {
        account.setCreateBy(SecurityUtils.getUserId());
        account.setCreateName(currentUserName());
        account.setUpdateBy(SecurityUtils.getUserId());
        account.setUpdateName(currentUserName());
    }

    private void fillUpdateAudit(SupplierBankAccount account)
    {
        account.setUpdateBy(SecurityUtils.getUserId());
        account.setUpdateName(currentUserName());
    }

    /** 当前登录用户的中文姓名快照（create_name / update_name） */
    private String currentUserName()
    {
        return SecurityUtils.getLoginUser().getUser().getCnName();
    }
}