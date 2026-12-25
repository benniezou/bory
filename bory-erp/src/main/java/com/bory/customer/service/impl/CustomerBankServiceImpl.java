package com.bory.customer.service.impl;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.UpdateFieldUtils;
import com.bory.common.utils.security.BankAccountCipher;
import com.bory.customer.domain.Customer;
import com.bory.customer.domain.CustomerBank;
import com.bory.customer.mapper.CustomerBankMapper;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.service.ICustomerBankService;
import com.bory.customer.service.ICustomerChangeLogService;
import com.bory.customer.support.CustomerBatchGuard;
import com.bory.customer.support.CustomerDataScopeSupport;
import com.bory.customer.support.CustomerMaskUtils;

/**
 * 客户银行账户Service业务层处理
 *
 * @author bory
 * @date 2026-11-30
 */
@Service
public class CustomerBankServiceImpl extends ServiceImpl<CustomerBankMapper, CustomerBank> implements ICustomerBankService
{
    private static final String FLAG_YES = "1";

    private static final String FLAG_NO = "0";

    private static final String DEFAULT_CURRENCY = "CNY";

    private static final String MODULE_BANK = "BANK";

    @Autowired
    private CustomerBankMapper bankMapper;

    @Autowired
    private CustomerMapper customerMapper;

    @Autowired
    private BankAccountCipher bankAccountCipher;

    @Autowired
    private ICustomerChangeLogService changeLogService;

    @Override
    public List<CustomerBank> selectBankListByCustomerId(Long customerId)
    {
        if (customerId == null)
        {
            throw new ServiceException("客户ID不能为空");
        }
        if (CustomerDataScopeSupport.isRestricted())
        {
            Customer customer = customerMapper.selectById(customerId);
            if (customer != null)
            {
                CustomerDataScopeSupport.assertAccessible(customer);
            }
        }
        return bankMapper.selectList(new LambdaQueryWrapper<CustomerBank>()
                .eq(CustomerBank::getCustomerId, customerId)
                .orderByDesc(CustomerBank::getIsDefault)
                .orderByAsc(CustomerBank::getGmtCreate));
    }

    @Override
    public CustomerBank selectBankById(Long id)
    {
        if (id == null)
        {
            return null;
        }
        CustomerBank bank = bankMapper.selectById(id);
        if (bank != null && CustomerDataScopeSupport.isRestricted())
        {
            CustomerDataScopeSupport.assertAccessible(customerMapper.selectById(bank.getCustomerId()));
        }
        return bank;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int saveBank(CustomerBank bank)
    {
        if (bank.getId() == null)
        {
            return insertBank(bank);
        }
        return updateBank(bank);
    }

    private int insertBank(CustomerBank bank)
    {
        Customer customer = requireCustomer(bank.getCustomerId());
        bank.setId(null);
        bank.setDelFlag(null);
        normalize(bank);
        requireText(bank.getAccountName(), "开户名称不能为空");
        requireText(bank.getBankName(), "开户银行不能为空");
        requireText(bank.getBankAccountNo(), "银行账号不能为空");
        bank.setCurrency(StringUtils.isEmpty(bank.getCurrency()) ? DEFAULT_CURRENCY : bank.getCurrency());
        bank.setIsDefault(StringUtils.isEmpty(bank.getIsDefault()) ? FLAG_NO : bank.getIsDefault());
        bank.setStatus(StringUtils.isEmpty(bank.getStatus()) ? "0" : bank.getStatus());
        applySecret(bank);
        ensureUniqueHash(bank.getCustomerId(), bank.getBankAccountHash(), null);
        if (FLAG_YES.equals(bank.getIsDefault()))
        {
            clearDefault(bank.getCustomerId(), null);
        }
        fillAudit(bank, true);
        try
        {
            int rows = bankMapper.insert(bank);
            changeLogService.record(customer, MODULE_BANK, "CREATE", null, snapshot(bank), null);
            return rows;
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException(duplicateConflictMessage(e), HttpStatus.CONFLICT);
        }
    }

    private int updateBank(CustomerBank bank)
    {
        CustomerBank existing = bankMapper.selectById(bank.getId());
        if (existing == null)
        {
            throw new ServiceException("银行账户不存在或已删除");
        }
        Customer customer = requireCustomer(existing.getCustomerId());
        bank.setCustomerId(existing.getCustomerId());
        bank.setDelFlag(null);
        if (bank.getAccountName() != null && StringUtils.isBlank(bank.getAccountName()))
        {
            throw new ServiceException("开户名称不能为空");
        }
        if (bank.getBankName() != null && StringUtils.isBlank(bank.getBankName()))
        {
            throw new ServiceException("开户银行不能为空");
        }
        // 账号留空沿用原密文；填写则重新加密并更新指纹/末四位
        if (StringUtils.isNotBlank(bank.getBankAccountNo()))
        {
            applySecret(bank);
            ensureUniqueHash(existing.getCustomerId(), bank.getBankAccountHash(), existing.getId());
        }
        // 空串 = 显式清空：必须在 normalize 把空串吞成 null 之前记下来（DEF-019）
        boolean clearRemark = UpdateFieldUtils.isClearIntent(bank.getRemark());
        normalize(bank);
        if (FLAG_YES.equals(bank.getIsDefault()))
        {
            clearDefault(existing.getCustomerId(), existing.getId());
        }
        fillAudit(bank, false);
        try
        {
            int rows = bankMapper.updateById(bank);
            if (clearRemark)
            {
                // updateById 跳过 null 字段，清空意图得单独落一条 SET remark = NULL（DEF-019）；
                // 必须补在下面日志快照之前，否则日志看不到这次置空
                bankMapper.update(null, Wrappers.<CustomerBank>lambdaUpdate()
                        .set(CustomerBank::getRemark, null)
                        .eq(CustomerBank::getId, bank.getId()));
            }
            CustomerBank after = bankMapper.selectById(existing.getId());
            changeLogService.record(customer, MODULE_BANK, "UPDATE", snapshot(existing), snapshot(after), null);
            return rows;
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException(duplicateConflictMessage(e), HttpStatus.CONFLICT);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteBankByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            return 0;
        }
        CustomerBatchGuard.assertWithinLimit(ids);
        int rows = 0;
        for (Long id : ids)
        {
            CustomerBank existing = bankMapper.selectById(id);
            if (existing == null)
            {
                continue;
            }
            Customer customer = customerMapper.selectById(existing.getCustomerId());
            CustomerDataScopeSupport.assertAccessible(customer);
            rows += bankMapper.deleteById(id);
            changeLogService.record(existing.getCustomerId(),
                    customer == null ? null : customer.getCustomerCode(),
                    MODULE_BANK, "DELETE", snapshot(existing), null, null);
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int setDefaultBank(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("账户ID不能为空");
        }
        CustomerBank existing = bankMapper.selectById(id);
        if (existing == null)
        {
            throw new ServiceException("银行账户不存在或已删除");
        }
        Customer customer = requireCustomer(existing.getCustomerId());
        clearDefault(existing.getCustomerId(), existing.getId());
        int rows = bankMapper.update(null, new LambdaUpdateWrapper<CustomerBank>()
                .eq(CustomerBank::getId, id)
                .set(CustomerBank::getIsDefault, FLAG_YES)
                .set(CustomerBank::getUpdateBy, SecurityUtils.getUsername())
                .set(CustomerBank::getGmtModified, new Date()));
        CustomerBank after = bankMapper.selectById(id);
        changeLogService.record(customer, MODULE_BANK, "DEFAULT", snapshot(existing), snapshot(after), null);
        return rows;
    }

    private Customer requireCustomer(Long customerId)
    {
        if (customerId == null)
        {
            throw new ServiceException("客户ID不能为空");
        }
        Customer customer = customerMapper.selectById(customerId);
        if (customer == null)
        {
            throw new ServiceException("客户不存在或已删除");
        }
        CustomerDataScopeSupport.assertAccessible(customer);
        return customer;
    }

    private void applySecret(CustomerBank bank)
    {
        String accountNo = bank.getBankAccountNo();
        bank.setBankAccountCiphertext(bankAccountCipher.encrypt(accountNo));
        bank.setBankAccountHash(bankAccountCipher.hash(accountNo));
        bank.setBankAccountLast4(bankAccountCipher.last4(accountNo));
    }

    private void ensureUniqueHash(Long customerId, String hash, Long excludeId)
    {
        Long count = bankMapper.selectCount(new LambdaQueryWrapper<CustomerBank>()
                .eq(CustomerBank::getCustomerId, customerId)
                .eq(CustomerBank::getBankAccountHash, hash)
                .ne(excludeId != null, CustomerBank::getId, excludeId));
        if (count != null && count > 0)
        {
            throw new ServiceException("该银行账号已存在，请勿重复录入", HttpStatus.CONFLICT);
        }
    }

    private static String duplicateConflictMessage(DuplicateKeyException e)
    {
        Throwable cause = e.getMostSpecificCause();
        String message = cause == null ? null : cause.getMessage();
        if (message == null)
        {
            message = e.getMessage();
        }
        if (message != null && message.contains("uk_bank_active_hash"))
        {
            return "该银行账号已存在，请勿重复录入";
        }
        return "该客户已存在默认银行账户，请刷新后重试";
    }

    private void clearDefault(Long customerId, Long excludeId)
    {
        bankMapper.update(null, new LambdaUpdateWrapper<CustomerBank>()
                .eq(CustomerBank::getCustomerId, customerId)
                .eq(CustomerBank::getIsDefault, FLAG_YES)
                .ne(excludeId != null, CustomerBank::getId, excludeId)
                .set(CustomerBank::getIsDefault, FLAG_NO)
                .set(CustomerBank::getUpdateBy, SecurityUtils.getUsername())
                .set(CustomerBank::getGmtModified, new Date()));
    }

    private void normalize(CustomerBank bank)
    {
        bank.setAccountName(StringUtils.trimToNull(bank.getAccountName()));
        bank.setBankName(StringUtils.trimToNull(bank.getBankName()));
        bank.setBankBranch(StringUtils.trimToNull(bank.getBankBranch()));
        bank.setBankCode(StringUtils.trimToNull(bank.getBankCode()));
        bank.setSwiftCode(StringUtils.trimToNull(bank.getSwiftCode()));
        bank.setRemark(StringUtils.trimToNull(bank.getRemark()));
        if (StringUtils.isNotEmpty(bank.getCurrency()))
        {
            bank.setCurrency(bank.getCurrency().trim().toUpperCase());
        }
    }

    private void requireText(String value, String message)
    {
        if (StringUtils.isBlank(value))
        {
            throw new ServiceException(message);
        }
    }

    private void fillAudit(CustomerBank bank, boolean insert)
    {
        String operator = SecurityUtils.getUsername();
        bank.setUpdateBy(operator);
        if (insert)
        {
            bank.setCreateBy(operator);
        }
    }

    /** 日志快照：账号只出末四位 */
    private Map<String, Object> snapshot(CustomerBank bank)
    {
        if (bank == null)
        {
            return null;
        }
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", bank.getId());
        item.put("accountName", bank.getAccountName());
        item.put("bankName", bank.getBankName());
        item.put("bankBranch", bank.getBankBranch());
        item.put("accountMasked", CustomerMaskUtils.maskBankAccount(bank.getBankAccountLast4()));
        item.put("currency", bank.getCurrency());
        item.put("isDefault", bank.getIsDefault());
        item.put("status", bank.getStatus());
        return item;
    }
}
