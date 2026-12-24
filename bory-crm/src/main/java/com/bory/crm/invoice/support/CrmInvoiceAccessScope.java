package com.bory.crm.invoice.support;

import java.io.Serializable;

/**
 * 开票申请单条数据范围归属（合同优先、客户兜底），由自定义只读 SQL 聚合得到。
 */
public class CrmInvoiceAccessScope implements Serializable
{
    private static final long serialVersionUID = 1L;

    private Long deptId;

    private Long ownerEmployeeId;

    public Long getDeptId()
    {
        return deptId;
    }

    public void setDeptId(Long deptId)
    {
        this.deptId = deptId;
    }

    public Long getOwnerEmployeeId()
    {
        return ownerEmployeeId;
    }

    public void setOwnerEmployeeId(Long ownerEmployeeId)
    {
        this.ownerEmployeeId = ownerEmployeeId;
    }
}
