package com.bory.customer.service.impl;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.UpdateFieldUtils;
import com.bory.customer.domain.Customer;
import com.bory.customer.domain.CustomerContact;
import com.bory.customer.mapper.CustomerContactMapper;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.service.ICustomerChangeLogService;
import com.bory.customer.service.ICustomerContactService;
import com.bory.customer.support.CustomerBatchGuard;
import com.bory.customer.support.CustomerDataScopeSupport;
import com.bory.customer.support.CustomerMaskUtils;

/**
 * 客户联系人Service业务层处理
 * <p>
 * 「每个客户最多一个首要联系人」由服务层保证：写入前先把同客户其他联系人的 is_default
 * 降级为 0，库端由生成列 uk_contact_default 兜底（软删后自动释放唯一键）。
 * 删除为逻辑删除（del_flag 0/2），每次写操作同步记审计日志（手机号掩码）。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@Service
public class CustomerContactServiceImpl extends ServiceImpl<CustomerContactMapper, CustomerContact> implements ICustomerContactService
{
    /** 是否标记：是 */
    private static final String FLAG_YES = "1";

    /** 是否标记：否 */
    private static final String FLAG_NO = "0";

    /** 角色定位默认值：1（关键决策人） */
    private static final String DEFAULT_ROLE_TYPE = "1";

    /** 联系人状态默认值：0（启用） */
    private static final String DEFAULT_STATUS = "0";

    /** 邮箱格式（部分更新不触发 bean @Valid，服务层兜底） */
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final String MODULE_CONTACT = "CONTACT";

    @Autowired
    private CustomerContactMapper contactMapper;

    @Autowired
    private CustomerMapper customerMapper;

    @Autowired
    private ICustomerChangeLogService changeLogService;

    @Override
    public List<CustomerContact> selectContactListByCustomerId(Long customerId, boolean unmask)
    {
        requireCustomerId(customerId);
        assertCustomerReadable(customerId);
        List<CustomerContact> contacts = contactMapper.selectList(new LambdaQueryWrapper<CustomerContact>()
                .eq(CustomerContact::getCustomerId, customerId)
                .orderByDesc(CustomerContact::getIsDefault)
                .orderByAsc(CustomerContact::getGmtCreate));
        if (!unmask)
        {
            contacts.forEach(CustomerMaskUtils::maskContact);
        }
        return contacts;
    }

    @Override
    public CustomerContact selectContactById(Long id, boolean unmask)
    {
        CustomerContact contact = contactMapper.selectById(id);
        if (contact != null && CustomerDataScopeSupport.isRestricted())
        {
            CustomerDataScopeSupport.assertAccessible(customerMapper.selectById(contact.getCustomerId()));
        }
        if (contact != null && !unmask)
        {
            CustomerMaskUtils.maskContact(contact);
        }
        return contact;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertContact(CustomerContact contact)
    {
        requireCustomerId(contact.getCustomerId());
        Customer customer = customerMapper.selectById(contact.getCustomerId());
        if (customer == null)
        {
            throw new ServiceException("客户不存在或已删除");
        }
        CustomerDataScopeSupport.assertAccessible(customer);
        contact.setId(null);
        contact.setDelFlag(null);
        normalizeFields(contact);
        if (StringUtils.isBlank(contact.getContactName()))
        {
            throw new ServiceException("联系人姓名不能为空");
        }
        if (StringUtils.isBlank(contact.getMobile()))
        {
            throw new ServiceException("手机号/座机不能为空");
        }
        contact.setRoleType(StringUtils.isEmpty(contact.getRoleType()) ? DEFAULT_ROLE_TYPE : contact.getRoleType());
        contact.setIsDefault(StringUtils.isEmpty(contact.getIsDefault()) ? FLAG_NO : contact.getIsDefault());
        contact.setStatus(StringUtils.isEmpty(contact.getStatus()) ? DEFAULT_STATUS : contact.getStatus());
        if (FLAG_YES.equals(contact.getIsDefault()))
        {
            clearDefault(contact.getCustomerId(), null);
        }
        fillAudit(contact, true);
        try
        {
            int rows = contactMapper.insert(contact);
            changeLogService.record(customer, MODULE_CONTACT, "CREATE", null, snapshot(contact), null);
            return rows;
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该客户已存在首要联系人，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateContact(CustomerContact contact)
    {
        if (contact.getId() == null)
        {
            throw new ServiceException("联系人ID不能为空");
        }
        CustomerContact existing = contactMapper.selectById(contact.getId());
        if (existing == null)
        {
            throw new ServiceException("联系人不存在或已删除");
        }
        Customer customer = customerMapper.selectById(existing.getCustomerId());
        CustomerDataScopeSupport.assertAccessible(customer);
        // 无明文权限的前端把列表/详情里的掩码原样回传时不得覆盖库中真实值：
        // 提交值与现库掩码形态完全一致即视为「未修改」，置空后 updateById 跳过该列
        String maskedMobile = CustomerMaskUtils.maskMobile(existing.getMobile());
        if (contact.getMobile() != null && maskedMobile != null
                && maskedMobile.equals(contact.getMobile().trim()))
        {
            contact.setMobile(null);
        }
        String maskedEmail = CustomerMaskUtils.maskEmail(existing.getEmail());
        if (contact.getEmail() != null && maskedEmail != null
                && maskedEmail.equals(contact.getEmail().trim()))
        {
            contact.setEmail(null);
        }
        // 归属客户不允许通过修改接口变更
        contact.setCustomerId(existing.getCustomerId());
        contact.setDelFlag(null);
        // 部分字段更新：显式提交空姓名/空电话视为非法，未提交（null）则保持原值
        if (contact.getContactName() != null && StringUtils.isBlank(contact.getContactName()))
        {
            throw new ServiceException("联系人姓名不能为空");
        }
        if (contact.getMobile() != null && StringUtils.isBlank(contact.getMobile()))
        {
            throw new ServiceException("手机号/座机不能为空");
        }
        // 部分更新不触发 bean @Valid：email 格式/长度、isDefault/status 枚举在此兜底
        if (contact.getEmail() != null && StringUtils.isNotBlank(contact.getEmail()))
        {
            String email = contact.getEmail().trim();
            if (email.length() > 128)
            {
                throw new ServiceException("邮箱长度不能超过128个字符");
            }
            if (!EMAIL_PATTERN.matcher(email).matches())
            {
                throw new ServiceException("邮箱格式不正确");
            }
        }
        if (contact.getIsDefault() != null
                && !FLAG_YES.equals(contact.getIsDefault()) && !FLAG_NO.equals(contact.getIsDefault()))
        {
            throw new ServiceException("是否首要联系人只能是0（否）或1（是）");
        }
        if (contact.getStatus() != null
                && !FLAG_YES.equals(contact.getStatus()) && !FLAG_NO.equals(contact.getStatus()))
        {
            throw new ServiceException("联系人状态只能是0（启用）或1（停用）");
        }
        // 空串 = 显式清空：必须在 normalizeFields 把空串吞成 null 之前记下来（DEF-019）
        boolean clearRemark = UpdateFieldUtils.isClearIntent(contact.getRemark());
        normalizeFields(contact);
        if (FLAG_YES.equals(contact.getIsDefault()))
        {
            clearDefault(existing.getCustomerId(), contact.getId());
        }
        fillAudit(contact, false);
        try
        {
            int rows = contactMapper.updateById(contact);
            if (clearRemark)
            {
                // updateById 跳过 null 字段，清空意图得单独落一条 SET remark = NULL（DEF-019）；
                // 必须补在下面日志快照之前，否则日志看不到这次置空
                contactMapper.update(null, Wrappers.<CustomerContact>lambdaUpdate()
                        .set(CustomerContact::getRemark, null)
                        .eq(CustomerContact::getId, contact.getId()));
            }
            changeLogService.record(existing.getCustomerId(),
                    customer == null ? null : customer.getCustomerCode(),
                    MODULE_CONTACT, "UPDATE", snapshot(existing), snapshot(contactMapper.selectById(existing.getId())), null);
            return rows;
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该客户已存在首要联系人，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteContactByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            return 0;
        }
        CustomerBatchGuard.assertWithinLimit(ids);
        int rows = 0;
        for (Long id : ids)
        {
            CustomerContact existing = contactMapper.selectById(id);
            if (existing == null)
            {
                continue;
            }
            Customer customer = customerMapper.selectById(existing.getCustomerId());
            CustomerDataScopeSupport.assertAccessible(customer);
            rows += contactMapper.deleteById(id);
            changeLogService.record(existing.getCustomerId(),
                    customer == null ? null : customer.getCustomerCode(),
                    MODULE_CONTACT, "DELETE", snapshot(existing), null, null);
        }
        return rows;
    }

    /** 降级该客户的其他首要联系人；excludeId 用于修改场景排除自己 */
    private void clearDefault(Long customerId, Long excludeId)
    {
        contactMapper.update(null, new LambdaUpdateWrapper<CustomerContact>()
                .eq(CustomerContact::getCustomerId, customerId)
                .eq(CustomerContact::getIsDefault, FLAG_YES)
                .ne(excludeId != null, CustomerContact::getId, excludeId)
                .set(CustomerContact::getIsDefault, FLAG_NO)
                .set(CustomerContact::getUpdateBy, SecurityUtils.getUsername()));
    }

    private void normalizeFields(CustomerContact contact)
    {
        contact.setContactName(StringUtils.trimToNull(contact.getContactName()));
        contact.setGender(StringUtils.trimToNull(contact.getGender()));
        contact.setRoleType(StringUtils.trimToNull(contact.getRoleType()));
        contact.setPosition(StringUtils.trimToNull(contact.getPosition()));
        contact.setDepartment(StringUtils.trimToNull(contact.getDepartment()));
        contact.setMobile(StringUtils.trimToNull(contact.getMobile()));
        contact.setWechat(StringUtils.trimToNull(contact.getWechat()));
        contact.setEmail(StringUtils.trimToNull(contact.getEmail()));
        contact.setRemark(StringUtils.trimToNull(contact.getRemark()));
    }

    private void assertCustomerReadable(Long customerId)
    {
        if (CustomerDataScopeSupport.isRestricted())
        {
            Customer customer = customerMapper.selectById(customerId);
            if (customer != null)
            {
                CustomerDataScopeSupport.assertAccessible(customer);
            }
        }
    }

    private void requireCustomerId(Long customerId)
    {
        if (customerId == null)
        {
            throw new ServiceException("客户ID不能为空");
        }
    }

    private void fillAudit(CustomerContact contact, boolean insert)
    {
        String operator = SecurityUtils.getUsername();
        contact.setUpdateBy(operator);
        if (insert)
        {
            contact.setCreateBy(operator);
        }
    }

    /** 日志快照：手机号与邮箱均掩码 */
    private Map<String, Object> snapshot(CustomerContact contact)
    {
        if (contact == null)
        {
            return null;
        }
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", contact.getId());
        item.put("contactName", contact.getContactName());
        item.put("gender", contact.getGender());
        item.put("roleType", contact.getRoleType());
        item.put("position", contact.getPosition());
        item.put("department", contact.getDepartment());
        item.put("mobileMasked", CustomerMaskUtils.maskMobile(contact.getMobile()));
        item.put("wechat", contact.getWechat());
        item.put("emailMasked", CustomerMaskUtils.maskEmail(contact.getEmail()));
        item.put("isDefault", contact.getIsDefault());
        item.put("status", contact.getStatus());
        return item;
    }
}
