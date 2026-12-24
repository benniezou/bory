package com.bory.weaver.pojo.dept.params;

import java.io.Serializable;

/**
 * E10 同步部门-数据规则：决定 syncDepartment 按什么口径判重（命中则更新，否则新增）。
 */
public class DeptSyncDataRule implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 组织（含分部、部门）规则（必填）：id / name / code */
    private String department;

    /** 人员规则：id / username / job_num */
    private String employee;

    public DeptSyncDataRule()
    {
    }

    public DeptSyncDataRule(String department, String employee)
    {
        this.department = department;
        this.employee = employee;
    }

    public String getDepartment()
    {
        return department;
    }

    public void setDepartment(String department)
    {
        this.department = department;
    }

    public String getEmployee()
    {
        return employee;
    }

    public void setEmployee(String employee)
    {
        this.employee = employee;
    }
}
