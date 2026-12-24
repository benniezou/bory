package com.bory.customer.service.impl;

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
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.UpdateFieldUtils;
import com.bory.customer.domain.Customer;
import com.bory.customer.domain.CustomerAddress;
import com.bory.customer.mapper.CustomerAddressMapper;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.service.ICustomerAddressService;
import com.bory.customer.service.ICustomerChangeLogService;
import com.bory.customer.support.CustomerBatchGuard;
import com.bory.customer.support.CustomerDataScopeSupport;
import com.bory.customer.support.CustomerMaskUtils;

/**
 * 客户地址簿Service业务层处理
 * <p>
 * 「同一客户同一地址类型最多一个默认地址」由服务层保证：写入前把同客户同类型的其他
 * 默认地址降级为 0，库端由生成列 uk_address_default 兜底（软删后自动释放唯一键）。
 * 删除为逻辑删除（del_flag 0/2），每次写操作同步记审计日志（收货电话掩码）。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@Service
public class CustomerAddressServiceImpl extends ServiceImpl<CustomerAddressMapper, CustomerAddress> implements ICustomerAddressService
{
    /** 是否标记：是 */
    private static final String FLAG_YES = "1";

    /** 是否标记：否 */
    private static final String FLAG_NO = "0";

    /** 地址类型默认值：1（收货地址） */
    private static final String DEFAULT_ADDRESS_TYPE = "1";

    /** 地址状态默认值：0（启用） */
    private static final String DEFAULT_STATUS = "0";

    private static final String MODULE_ADDRESS = "ADDRESS";

    @Autowired
    private CustomerAddressMapper addressMapper;

    @Autowired
    private CustomerMapper customerMapper;

    @Autowired
    private ICustomerChangeLogService changeLogService;

    @Override
    public List<CustomerAddress> selectAddressListByCustomerId(Long customerId, boolean unmask)
    {
        requireCustomerId(customerId);
        assertCustomerReadable(customerId);
        List<CustomerAddress> addresses = addressMapper.selectList(new LambdaQueryWrapper<CustomerAddress>()
                .eq(CustomerAddress::getCustomerId, customerId)
                .orderByDesc(CustomerAddress::getIsDefault)
                .orderByAsc(CustomerAddress::getGmtCreate));
        if (!unmask)
        {
            addresses.forEach(CustomerMaskUtils::maskAddress);
        }
        return addresses;
    }

    @Override
    public CustomerAddress selectAddressById(Long id, boolean unmask)
    {
        CustomerAddress address = addressMapper.selectById(id);
        if (address != null && CustomerDataScopeSupport.isRestricted())
        {
            CustomerDataScopeSupport.assertAccessible(customerMapper.selectById(address.getCustomerId()));
        }
        if (address != null && !unmask)
        {
            CustomerMaskUtils.maskAddress(address);
        }
        return address;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertAddress(CustomerAddress address)
    {
        requireCustomerId(address.getCustomerId());
        Customer customer = customerMapper.selectById(address.getCustomerId());
        if (customer == null)
        {
            throw new ServiceException("客户不存在或已删除");
        }
        CustomerDataScopeSupport.assertAccessible(customer);
        address.setId(null);
        address.setDelFlag(null);
        normalizeFields(address);
        if (StringUtils.isBlank(address.getReceiverName()))
        {
            throw new ServiceException("收件人不能为空");
        }
        if (StringUtils.isBlank(address.getReceiverMobile()))
        {
            throw new ServiceException("收货电话不能为空");
        }
        if (StringUtils.isBlank(address.getDetailAddress()))
        {
            throw new ServiceException("详细地址不能为空");
        }
        address.setAddressType(StringUtils.isEmpty(address.getAddressType())
                ? DEFAULT_ADDRESS_TYPE : address.getAddressType());
        address.setIsDefault(StringUtils.isEmpty(address.getIsDefault()) ? FLAG_NO : address.getIsDefault());
        address.setStatus(StringUtils.isEmpty(address.getStatus()) ? DEFAULT_STATUS : address.getStatus());
        if (FLAG_YES.equals(address.getIsDefault()))
        {
            clearDefault(address.getCustomerId(), address.getAddressType(), null);
        }
        fillAudit(address, true);
        try
        {
            int rows = addressMapper.insert(address);
            changeLogService.record(customer, MODULE_ADDRESS, "CREATE", null, snapshot(address), null);
            return rows;
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该客户该地址类型已存在默认地址，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateAddress(CustomerAddress address)
    {
        if (address.getId() == null)
        {
            throw new ServiceException("地址ID不能为空");
        }
        CustomerAddress existing = addressMapper.selectById(address.getId());
        if (existing == null)
        {
            throw new ServiceException("地址不存在或已删除");
        }
        Customer customer = customerMapper.selectById(existing.getCustomerId());
        CustomerDataScopeSupport.assertAccessible(customer);
        // 无明文权限的前端把列表/详情里的掩码原样回传时不得覆盖库中真实电话
        String maskedMobile = CustomerMaskUtils.maskMobile(existing.getReceiverMobile());
        if (address.getReceiverMobile() != null && maskedMobile != null
                && maskedMobile.equals(address.getReceiverMobile().trim()))
        {
            address.setReceiverMobile(null);
        }
        // 归属客户不允许通过修改接口变更
        address.setCustomerId(existing.getCustomerId());
        address.setDelFlag(null);
        // 部分字段更新：显式提交空必填项视为非法，未提交（null）则保持原值
        if (address.getReceiverName() != null && StringUtils.isBlank(address.getReceiverName()))
        {
            throw new ServiceException("收件人不能为空");
        }
        if (address.getReceiverMobile() != null && StringUtils.isBlank(address.getReceiverMobile()))
        {
            throw new ServiceException("收货电话不能为空");
        }
        if (address.getDetailAddress() != null && StringUtils.isBlank(address.getDetailAddress()))
        {
            throw new ServiceException("详细地址不能为空");
        }
        // 部分更新不触发 bean @Valid：status/isDefault 枚举在此兜底
        if (address.getStatus() != null
                && !FLAG_YES.equals(address.getStatus()) && !FLAG_NO.equals(address.getStatus()))
        {
            throw new ServiceException("地址状态只能是0（启用）或1（停用）");
        }
        if (address.getIsDefault() != null
                && !FLAG_YES.equals(address.getIsDefault()) && !FLAG_NO.equals(address.getIsDefault()))
        {
            throw new ServiceException("是否默认地址只能是0（否）或1（是）");
        }
        // 空串 = 显式清空：必须在 normalizeFields 把空串吞成 null 之前记下来（DEF-019）
        boolean clearRemark = UpdateFieldUtils.isClearIntent(address.getRemark());
        normalizeFields(address);
        // 未提交地址类型时，按库中原类型降级其他默认地址
        String effectiveType = StringUtils.isNotEmpty(address.getAddressType())
                ? address.getAddressType() : existing.getAddressType();
        if (FLAG_YES.equals(address.getIsDefault()))
        {
            clearDefault(existing.getCustomerId(), effectiveType, address.getId());
        }
        fillAudit(address, false);
        try
        {
            int rows = addressMapper.updateById(address);
            if (clearRemark)
            {
                // updateById 跳过 null 字段，清空意图得单独落一条 SET remark = NULL（DEF-019）；
                // 必须补在下面日志快照之前，否则日志看不到这次置空
                addressMapper.update(null, Wrappers.<CustomerAddress>lambdaUpdate()
                        .set(CustomerAddress::getRemark, null)
                        .eq(CustomerAddress::getId, address.getId()));
            }
            changeLogService.record(existing.getCustomerId(),
                    customer == null ? null : customer.getCustomerCode(),
                    MODULE_ADDRESS, "UPDATE", snapshot(existing), snapshot(addressMapper.selectById(existing.getId())), null);
            return rows;
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该客户该地址类型已存在默认地址，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteAddressByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            return 0;
        }
        CustomerBatchGuard.assertWithinLimit(ids);
        int rows = 0;
        for (Long id : ids)
        {
            CustomerAddress existing = addressMapper.selectById(id);
            if (existing == null)
            {
                continue;
            }
            Customer customer = customerMapper.selectById(existing.getCustomerId());
            CustomerDataScopeSupport.assertAccessible(customer);
            rows += addressMapper.deleteById(id);
            changeLogService.record(existing.getCustomerId(),
                    customer == null ? null : customer.getCustomerCode(),
                    MODULE_ADDRESS, "DELETE", snapshot(existing), null, null);
        }
        return rows;
    }

    /** 降级该客户同地址类型的其他默认地址；excludeId 用于修改场景排除自己 */
    private void clearDefault(Long customerId, String addressType, Long excludeId)
    {
        addressMapper.update(null, new LambdaUpdateWrapper<CustomerAddress>()
                .eq(CustomerAddress::getCustomerId, customerId)
                .eq(StringUtils.isNotEmpty(addressType), CustomerAddress::getAddressType, addressType)
                .eq(CustomerAddress::getIsDefault, FLAG_YES)
                .ne(excludeId != null, CustomerAddress::getId, excludeId)
                .set(CustomerAddress::getIsDefault, FLAG_NO)
                .set(CustomerAddress::getUpdateBy, SecurityUtils.getUsername()));
    }

    private void normalizeFields(CustomerAddress address)
    {
        address.setAddressType(StringUtils.trimToNull(address.getAddressType()));
        address.setReceiverName(StringUtils.trimToNull(address.getReceiverName()));
        address.setReceiverMobile(StringUtils.trimToNull(address.getReceiverMobile()));
        address.setProvince(StringUtils.trimToNull(address.getProvince()));
        address.setCity(StringUtils.trimToNull(address.getCity()));
        address.setDistrict(StringUtils.trimToNull(address.getDistrict()));
        address.setPostalCode(StringUtils.trimToNull(address.getPostalCode()));
        address.setDetailAddress(StringUtils.trimToNull(address.getDetailAddress()));
        address.setRemark(StringUtils.trimToNull(address.getRemark()));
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

    private void fillAudit(CustomerAddress address, boolean insert)
    {
        String operator = SecurityUtils.getUsername();
        address.setUpdateBy(operator);
        if (insert)
        {
            address.setCreateBy(operator);
        }
    }

    /** 日志快照：收货电话掩码 */
    private Map<String, Object> snapshot(CustomerAddress address)
    {
        if (address == null)
        {
            return null;
        }
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", address.getId());
        item.put("addressType", address.getAddressType());
        item.put("receiverName", address.getReceiverName());
        item.put("receiverMobileMasked", CustomerMaskUtils.maskMobile(address.getReceiverMobile()));
        item.put("province", address.getProvince());
        item.put("city", address.getCity());
        item.put("district", address.getDistrict());
        item.put("postalCode", address.getPostalCode());
        item.put("detailAddress", address.getDetailAddress());
        item.put("internalSiteId", address.getInternalSiteId());
        item.put("isDefault", address.getIsDefault());
        item.put("status", address.getStatus());
        return item;
    }
}
