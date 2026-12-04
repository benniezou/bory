package com.bory.outsource.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 委外工序明细表，对应数据库表 os_order_operation。
 * <p>
 * 工序行按 operation_seq 排序，报工与收货数量回写到订单明细。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("os_order_operation")
public class OsOrderOperation extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderDetailId;

    private Integer operationSeq;

    private String operationCode;

    private String operationName;

    private BigDecimal planQty;

    private BigDecimal completedQty;

    private BigDecimal unitPrice;

    private BigDecimal amount;

    private String techRequirement;

    private String status;

    @TableLogic
    private String delFlag;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getOrderId()
    {
        return orderId;
    }

    public void setOrderId(Long orderId)
    {
        this.orderId = orderId;
    }

    public Long getOrderDetailId()
    {
        return orderDetailId;
    }

    public void setOrderDetailId(Long orderDetailId)
    {
        this.orderDetailId = orderDetailId;
    }

    public Integer getOperationSeq()
    {
        return operationSeq;
    }

    public void setOperationSeq(Integer operationSeq)
    {
        this.operationSeq = operationSeq;
    }

    public String getOperationCode()
    {
        return operationCode;
    }

    public void setOperationCode(String operationCode)
    {
        this.operationCode = operationCode;
    }

    public String getOperationName()
    {
        return operationName;
    }

    public void setOperationName(String operationName)
    {
        this.operationName = operationName;
    }

    public BigDecimal getPlanQty()
    {
        return planQty;
    }

    public void setPlanQty(BigDecimal planQty)
    {
        this.planQty = planQty;
    }

    public BigDecimal getCompletedQty()
    {
        return completedQty;
    }

    public void setCompletedQty(BigDecimal completedQty)
    {
        this.completedQty = completedQty;
    }

    public BigDecimal getUnitPrice()
    {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice)
    {
        this.unitPrice = unitPrice;
    }

    public BigDecimal getAmount()
    {
        return amount;
    }

    public void setAmount(BigDecimal amount)
    {
        this.amount = amount;
    }

    public String getTechRequirement()
    {
        return techRequirement;
    }

    public void setTechRequirement(String techRequirement)
    {
        this.techRequirement = techRequirement;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public String getDelFlag()
    {
        return delFlag;
    }

    public void setDelFlag(String delFlag)
    {
        this.delFlag = delFlag;
    }
}
