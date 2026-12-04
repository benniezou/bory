package com.bory.outsource.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 委外订单主表，对应数据库表 os_order。
 * <p>
 * 审核后行与用料锁定，修改只能走变更单；关闭前必须通过三清门禁。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("os_order")
public class OsOrder extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 委外订单号 */
    private String orderNo;

    /** 供应商ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    /** 供应商名称快照 */
    private String supplierName;

    /** PRODUCTION_ORDER/MRP_SUGGESTION/MANUAL */
    private String sourceType;

    /** 来源单号快照 */
    private String sourceRefNo;

    /** PROCESS/PRODUCT/MIXED */
    private String orderType;

    /** 外协仓 site.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long outWarehouseId;

    /** 收货仓 site.id，usage=WAREHOUSE */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inWarehouseId;

    /** 订单日期 */
    private LocalDate orderDate;

    /** 期望交付日期 */
    private LocalDate expectedDate;

    private String currencyCode;

    private BigDecimal taxRate;

    /** 含税总额 */
    private BigDecimal totalAmount;

    /** 未税总额 */
    private BigDecimal untaxedAmount;

    private String orderStatus;

    private String auditBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date auditTime;

    private String closeBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date closeTime;

    /** 0存在 2删除 */
    @TableLogic
    private String delFlag;

    /** 订单明细（聚合返回，不落库） */
    @TableField(exist = false)
    private List<OsOrderDetail> details;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getOrderNo()
    {
        return orderNo;
    }

    public void setOrderNo(String orderNo)
    {
        this.orderNo = orderNo;
    }

    public Long getSupplierId()
    {
        return supplierId;
    }

    public void setSupplierId(Long supplierId)
    {
        this.supplierId = supplierId;
    }

    public String getSupplierName()
    {
        return supplierName;
    }

    public void setSupplierName(String supplierName)
    {
        this.supplierName = supplierName;
    }

    public String getSourceType()
    {
        return sourceType;
    }

    public void setSourceType(String sourceType)
    {
        this.sourceType = sourceType;
    }

    public String getSourceRefNo()
    {
        return sourceRefNo;
    }

    public void setSourceRefNo(String sourceRefNo)
    {
        this.sourceRefNo = sourceRefNo;
    }

    public String getOrderType()
    {
        return orderType;
    }

    public void setOrderType(String orderType)
    {
        this.orderType = orderType;
    }

    public Long getOutWarehouseId()
    {
        return outWarehouseId;
    }

    public void setOutWarehouseId(Long outWarehouseId)
    {
        this.outWarehouseId = outWarehouseId;
    }

    public Long getInWarehouseId()
    {
        return inWarehouseId;
    }

    public void setInWarehouseId(Long inWarehouseId)
    {
        this.inWarehouseId = inWarehouseId;
    }

    public LocalDate getOrderDate()
    {
        return orderDate;
    }

    public void setOrderDate(LocalDate orderDate)
    {
        this.orderDate = orderDate;
    }

    public LocalDate getExpectedDate()
    {
        return expectedDate;
    }

    public void setExpectedDate(LocalDate expectedDate)
    {
        this.expectedDate = expectedDate;
    }

    public String getCurrencyCode()
    {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode)
    {
        this.currencyCode = currencyCode;
    }

    public BigDecimal getTaxRate()
    {
        return taxRate;
    }

    public void setTaxRate(BigDecimal taxRate)
    {
        this.taxRate = taxRate;
    }

    public BigDecimal getTotalAmount()
    {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount)
    {
        this.totalAmount = totalAmount;
    }

    public BigDecimal getUntaxedAmount()
    {
        return untaxedAmount;
    }

    public void setUntaxedAmount(BigDecimal untaxedAmount)
    {
        this.untaxedAmount = untaxedAmount;
    }

    public String getOrderStatus()
    {
        return orderStatus;
    }

    public void setOrderStatus(String orderStatus)
    {
        this.orderStatus = orderStatus;
    }

    public String getAuditBy()
    {
        return auditBy;
    }

    public void setAuditBy(String auditBy)
    {
        this.auditBy = auditBy;
    }

    public Date getAuditTime()
    {
        return auditTime;
    }

    public void setAuditTime(Date auditTime)
    {
        this.auditTime = auditTime;
    }

    public String getCloseBy()
    {
        return closeBy;
    }

    public void setCloseBy(String closeBy)
    {
        this.closeBy = closeBy;
    }

    public Date getCloseTime()
    {
        return closeTime;
    }

    public void setCloseTime(Date closeTime)
    {
        this.closeTime = closeTime;
    }

    public String getDelFlag()
    {
        return delFlag;
    }

    public void setDelFlag(String delFlag)
    {
        this.delFlag = delFlag;
    }

    public List<OsOrderDetail> getDetails()
    {
        return details;
    }

    public void setDetails(List<OsOrderDetail> details)
    {
        this.details = details;
    }
}
