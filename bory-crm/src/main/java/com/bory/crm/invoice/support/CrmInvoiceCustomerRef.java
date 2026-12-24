package com.bory.crm.invoice.support;

import java.io.Serializable;

/**
 * 开票申请跨模块只读客户引用（由 CrmInvoiceApplicationMapper.xml 自定义 SQL 查询，避免依赖并行模块 Java 类）。
 */
public class CrmInvoiceCustomerRef implements Serializable
{
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long companyId;

    private String customerName;

    private String taxpayerNo;

    private Long deptId;

    private Long ownerEmployeeId;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getCompanyId()
    {
        return companyId;
    }

    public void setCompanyId(Long companyId)
    {
        this.companyId = companyId;
    }

    public String getCustomerName()
    {
        return customerName;
    }

    public void setCustomerName(String customerName)
    {
        this.customerName = customerName;
    }

    public String getTaxpayerNo()
    {
        return taxpayerNo;
    }

    public void setTaxpayerNo(String taxpayerNo)
    {
        this.taxpayerNo = taxpayerNo;
    }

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
