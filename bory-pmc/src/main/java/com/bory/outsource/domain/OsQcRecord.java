package com.bory.outsource.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 委外质检记录表，对应数据库表 os_qc_record。
 * <p>
 * 追加型质检记录，无逻辑删除；判定结果驱动放行或扣款。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("os_qc_record")
public class OsQcRecord extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 收货单号-QC-行号，列宽预留拼接长度 */
    private String qcNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long receiptId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long receiptDetailId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderDetailId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long baselineId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    private String materialCode;

    private String materialName;

    private BigDecimal inspectionQty;

    private BigDecimal qualifiedQty;

    private BigDecimal rejectedQty;

    private BigDecimal scrapQty;

    /** COMPANY/SUPPLIER */
    private String dutyParty;

    /** REWORK/CONCESSION/SCRAP */
    private String disposeMethod;

    private String qcResult;

    private String inspectBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date inspectTime;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getQcNo()
    {
        return qcNo;
    }

    public void setQcNo(String qcNo)
    {
        this.qcNo = qcNo;
    }

    public Long getReceiptId()
    {
        return receiptId;
    }

    public void setReceiptId(Long receiptId)
    {
        this.receiptId = receiptId;
    }

    public Long getReceiptDetailId()
    {
        return receiptDetailId;
    }

    public void setReceiptDetailId(Long receiptDetailId)
    {
        this.receiptDetailId = receiptDetailId;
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

    public Long getBaselineId()
    {
        return baselineId;
    }

    public void setBaselineId(Long baselineId)
    {
        this.baselineId = baselineId;
    }

    public Long getMaterialId()
    {
        return materialId;
    }

    public void setMaterialId(Long materialId)
    {
        this.materialId = materialId;
    }

    public String getMaterialCode()
    {
        return materialCode;
    }

    public void setMaterialCode(String materialCode)
    {
        this.materialCode = materialCode;
    }

    public String getMaterialName()
    {
        return materialName;
    }

    public void setMaterialName(String materialName)
    {
        this.materialName = materialName;
    }

    public BigDecimal getInspectionQty()
    {
        return inspectionQty;
    }

    public void setInspectionQty(BigDecimal inspectionQty)
    {
        this.inspectionQty = inspectionQty;
    }

    public BigDecimal getQualifiedQty()
    {
        return qualifiedQty;
    }

    public void setQualifiedQty(BigDecimal qualifiedQty)
    {
        this.qualifiedQty = qualifiedQty;
    }

    public BigDecimal getRejectedQty()
    {
        return rejectedQty;
    }

    public void setRejectedQty(BigDecimal rejectedQty)
    {
        this.rejectedQty = rejectedQty;
    }

    public BigDecimal getScrapQty()
    {
        return scrapQty;
    }

    public void setScrapQty(BigDecimal scrapQty)
    {
        this.scrapQty = scrapQty;
    }

    public String getDutyParty()
    {
        return dutyParty;
    }

    public void setDutyParty(String dutyParty)
    {
        this.dutyParty = dutyParty;
    }

    public String getDisposeMethod()
    {
        return disposeMethod;
    }

    public void setDisposeMethod(String disposeMethod)
    {
        this.disposeMethod = disposeMethod;
    }

    public String getQcResult()
    {
        return qcResult;
    }

    public void setQcResult(String qcResult)
    {
        this.qcResult = qcResult;
    }

    public String getInspectBy()
    {
        return inspectBy;
    }

    public void setInspectBy(String inspectBy)
    {
        this.inspectBy = inspectBy;
    }

    public Date getInspectTime()
    {
        return inspectTime;
    }

    public void setInspectTime(Date inspectTime)
    {
        this.inspectTime = inspectTime;
    }
}
