package com.bory.customer.service;

import java.util.List;

import com.bory.customer.domain.Customer;
import com.bory.customer.domain.CustomerTag;

/**
 * 客户标签Service接口
 * <p>
 * 标签字典由种子预置（本期不提供维护页面），这里只负责客户绑定的查询与全量覆盖式绑定。
 * 列表页/详情页的标签由 fillTags 批量填充，避免逐客户查询。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public interface ICustomerTagService
{
    /**
     * 查询全部启用标签（按排序号）
     */
    List<CustomerTag> selectAllTags();

    /**
     * 查询指定客户已绑定的标签
     */
    List<CustomerTag> selectTagsByCustomerId(Long customerId);

    /**
     * 批量为客户列表填充标签（列表页用）
     */
    void fillTags(List<Customer> customers);

    /**
     * 全量覆盖客户标签绑定
     *
     * @param customerId 客户ID
     * @param tagIds     标签ID集合（空集合表示清空绑定）
     * @return 绑定后的标签数
     */
    int bindTags(Long customerId, List<Long> tagIds);
}
