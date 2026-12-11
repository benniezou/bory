package com.bory.customer.service;

import java.util.List;

import com.bory.customer.domain.Customer;
import com.bory.customer.domain.CustomerChangeLog;

/**
 * 客户变更审计日志Service接口
 * <p>
 * 日志只增不改（库端触发器禁止 UPDATE / DELETE），所有写操作在业务事务内调用 record。
 * 快照由调用方组装并完成敏感字段掩码，本服务只负责序列化、落库与查询。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public interface ICustomerChangeLogService
{
    /**
     * 记录一条变更日志
     *
     * @param customerId    客户ID
     * @param customerCode  客户编码快照
     * @param moduleType    模块：MASTER/CONTACT/ADDRESS/BANK/OWNER/TAG
     * @param operationType 操作：CREATE/UPDATE/DELETE/ASSIGN/DEFAULT/STATUS
     * @param before        变更前快照（可为 null）
     * @param after         变更后快照（可为 null）
     * @param reason        变更原因（可为 null）
     */
    void record(Long customerId, String customerCode, String moduleType, String operationType,
                Object before, Object after, String reason);

    /**
     * 记录一条变更日志（客户对象直传，适合主档操作）
     */
    void record(Customer customer, String moduleType, String operationType,
                Object before, Object after, String reason);

    /**
     * 查询指定客户的日志（按操作时间倒序）
     *
     * @param customerId 客户ID
     * @param moduleType 模块过滤，为空则查全部
     * @return 日志集合
     */
    List<CustomerChangeLog> selectLogs(Long customerId, String moduleType);
}
