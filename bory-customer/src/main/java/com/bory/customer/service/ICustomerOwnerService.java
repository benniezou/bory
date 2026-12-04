package com.bory.customer.service;

import java.util.List;

import com.bory.customer.domain.CustomerOwner;

/**
 * 客户负责人履历Service接口
 * <p>
 * 负责人模型为「公私海 + 履历」并存：customer.owner_user_id 表示当前归属，
 * customer_owner 按时间累计接任/移交记录；移交时双写（主档 + 履历）。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public interface ICustomerOwnerService
{
    /**
     * 查询客户负责人履历（按接任时间倒序）
     */
    List<CustomerOwner> selectOwnerHistory(Long customerId);

    /**
     * 移交客户：ownerUserId 为空表示退回公海池
     *
     * @param customerId  客户ID
     * @param ownerUserId 新负责人用户ID
     * @param poolStatus  归属状态（为空时按私海跟进中处理）
     * @param reason      移交原因
     * @return 受影响的行数
     */
    int assignOwner(Long customerId, Long ownerUserId, String poolStatus, String reason);
}
