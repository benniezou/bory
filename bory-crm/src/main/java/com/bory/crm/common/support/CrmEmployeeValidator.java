package com.bory.crm.common.support;

/**
 * CRM 员工负责人/参与人有效性校验端口。
 */
public interface CrmEmployeeValidator
{
    void requireActiveEmployee(Long employeeId, String label);
}
