package com.bory.crm.quote.domain;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmMainEntity;

/**
 * 销售报价主表 crm_quote
 */
@TableName("crm_quote")
public class CrmQuote extends CrmMainEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("quote_no")
    private String quoteNo;

    @TableField(value = "dept_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long deptId;

    @TableField(value = "owner_employee_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long ownerEmployeeId;

    @TableField("customer_id")
    private Long customerId;

    @TableField(value = "contact_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long contactId;

    @TableField("current_version_no")
    private Integer currentVersionNo;

    @TableField(value = "quote_status", updateStrategy = FieldStrategy.ALWAYS)
    private String quoteStatus;

    @TableField(value = "source_activity_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long sourceActivityId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "convert_contract_time", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime convertContractTime;

    @TableField(value = "remarks", updateStrategy = FieldStrategy.ALWAYS)
    private String remarks;

    public String getQuoteNo()
    {
        return quoteNo;
    }

    public void setQuoteNo(String quoteNo)
    {
        this.quoteNo = quoteNo;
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

    public Long getCustomerId()
    {
        return customerId;
    }

    public void setCustomerId(Long customerId)
    {
        this.customerId = customerId;
    }

    public Long getContactId()
    {
        return contactId;
    }

    public void setContactId(Long contactId)
    {
        this.contactId = contactId;
    }

    public Integer getCurrentVersionNo()
    {
        return currentVersionNo;
    }

    public void setCurrentVersionNo(Integer currentVersionNo)
    {
        this.currentVersionNo = currentVersionNo;
    }

    public String getQuoteStatus()
    {
        return quoteStatus;
    }

    public void setQuoteStatus(String quoteStatus)
    {
        this.quoteStatus = quoteStatus;
    }

    public Long getSourceActivityId()
    {
        return sourceActivityId;
    }

    public void setSourceActivityId(Long sourceActivityId)
    {
        this.sourceActivityId = sourceActivityId;
    }

    public LocalDateTime getConvertContractTime()
    {
        return convertContractTime;
    }

    public void setConvertContractTime(LocalDateTime convertContractTime)
    {
        this.convertContractTime = convertContractTime;
    }

    public String getRemarks()
    {
        return remarks;
    }

    public void setRemarks(String remarks)
    {
        this.remarks = remarks;
    }
}
