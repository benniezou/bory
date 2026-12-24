package com.bory.customer.service.impl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.customer.domain.Customer;
import com.bory.customer.domain.CustomerTag;
import com.bory.customer.domain.CustomerTagRel;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.mapper.CustomerTagMapper;
import com.bory.customer.mapper.CustomerTagRelMapper;
import com.bory.customer.service.ICustomerChangeLogService;
import com.bory.customer.service.ICustomerTagService;
import com.bory.customer.support.CustomerBatchGuard;
import com.bory.customer.support.CustomerDataScopeSupport;

/**
 * 客户标签Service业务层处理
 *
 * @author bory
 * @date 2026-11-30
 */
@Service
public class CustomerTagServiceImpl extends ServiceImpl<CustomerTagMapper, CustomerTag> implements ICustomerTagService
{
    private static final String MODULE_TAG = "TAG";

    @Autowired
    private CustomerTagMapper tagMapper;

    @Autowired
    private CustomerTagRelMapper tagRelMapper;

    @Autowired
    private CustomerMapper customerMapper;

    @Autowired
    private ICustomerChangeLogService changeLogService;

    @Override
    public List<CustomerTag> selectAllTags()
    {
        return tagMapper.selectList(new LambdaQueryWrapper<CustomerTag>()
                .eq(CustomerTag::getStatus, "0")
                .orderByAsc(CustomerTag::getSortOrder)
                .orderByAsc(CustomerTag::getId));
    }

    @Override
    public List<CustomerTag> selectTagsByCustomerId(Long customerId)
    {
        if (customerId == null)
        {
            return List.of();
        }
        if (CustomerDataScopeSupport.isRestricted())
        {
            Customer customer = customerMapper.selectById(customerId);
            if (customer != null)
            {
                CustomerDataScopeSupport.assertAccessible(customer);
            }
        }
        List<Long> tagIds = tagRelMapper.selectList(new LambdaQueryWrapper<CustomerTagRel>()
                        .eq(CustomerTagRel::getCustomerId, customerId))
                .stream().map(CustomerTagRel::getTagId).toList();
        if (tagIds.isEmpty())
        {
            return List.of();
        }
        List<CustomerTag> tags = tagMapper.selectByIds(tagIds);
        tags.sort(Comparator.comparing(CustomerTag::getSortOrder, Comparator.nullsLast(Integer::compareTo))
                .thenComparing(CustomerTag::getId));
        return tags;
    }

    @Override
    public void fillTags(List<Customer> customers)
    {
        if (customers == null || customers.isEmpty())
        {
            return;
        }
        List<Long> customerIds = customers.stream().map(Customer::getId).toList();
        List<CustomerTagRel> rels = tagRelMapper.selectList(new LambdaQueryWrapper<CustomerTagRel>()
                .in(CustomerTagRel::getCustomerId, customerIds));
        if (rels.isEmpty())
        {
            customers.forEach(customer -> customer.setTags(List.of()));
            return;
        }
        Set<Long> tagIds = rels.stream().map(CustomerTagRel::getTagId).collect(Collectors.toSet());
        Map<Long, CustomerTag> tagMap = tagMapper.selectByIds(tagIds).stream()
                .collect(Collectors.toMap(CustomerTag::getId, tag -> tag, (a, b) -> a));
        Map<Long, List<CustomerTag>> tagsByCustomer = new HashMap<>();
        for (CustomerTagRel rel : rels)
        {
            CustomerTag tag = tagMap.get(rel.getTagId());
            if (tag != null)
            {
                tagsByCustomer.computeIfAbsent(rel.getCustomerId(), key -> new ArrayList<>()).add(tag);
            }
        }
        for (Customer customer : customers)
        {
            List<CustomerTag> tags = tagsByCustomer.getOrDefault(customer.getId(), new ArrayList<>());
            tags.sort(Comparator.comparing(CustomerTag::getSortOrder, Comparator.nullsLast(Integer::compareTo))
                    .thenComparing(CustomerTag::getId));
            customer.setTags(tags);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int bindTags(Long customerId, List<Long> tagIds)
    {
        CustomerBatchGuard.assertWithinLimit(tagIds);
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
        List<CustomerTag> before = selectTagsByCustomerId(customerId);

        List<Long> targetIds = tagIds == null ? List.of() : new ArrayList<>(new LinkedHashSet<>(tagIds));
        List<CustomerTag> targetTags = List.of();
        if (!targetIds.isEmpty())
        {
            targetTags = tagMapper.selectByIds(targetIds);
            if (targetTags.size() != targetIds.size())
            {
                throw new ServiceException("部分标签不存在或已删除");
            }
            boolean disabled = targetTags.stream().anyMatch(tag -> !"0".equals(tag.getStatus()));
            if (disabled)
            {
                throw new ServiceException("存在已停用的标签，不能绑定");
            }
        }

        tagRelMapper.delete(new LambdaQueryWrapper<CustomerTagRel>()
                .eq(CustomerTagRel::getCustomerId, customerId));
        String operator = SecurityUtils.getUsername();
        Date now = new Date();
        for (Long tagId : targetIds)
        {
            CustomerTagRel rel = new CustomerTagRel();
            rel.setCustomerId(customerId);
            rel.setTagId(tagId);
            rel.setCreateBy(operator);
            rel.setCreateTime(now);
            tagRelMapper.insert(rel);
        }

        changeLogService.record(customer, MODULE_TAG, "BIND",
                tagNames(before), tagNames(selectTagsByCustomerId(customerId)), null);
        return targetIds.size();
    }

    private List<String> tagNames(List<CustomerTag> tags)
    {
        return tags == null ? List.of() : tags.stream().map(CustomerTag::getTagName).toList();
    }
}
