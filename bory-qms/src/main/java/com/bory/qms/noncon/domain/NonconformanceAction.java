package com.bory.qms.noncon.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 不合格处置执行记录，对应数据库表 qm_nonconformance_action
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_nonconformance_action")
public class NonconformanceAction implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 处置决定ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long dispositionId;

    /** 处置执行记录号 */
    private String actionNo;

    /** 状态：PENDING/IN_PROGRESS/WAIT_VERIFY/COMPLETED/FAILED/CANCELLED */
    private String actionStatus;

    /** 已处理数量 */
    private BigDecimal handledQty;

    /** 处理后合格数量 */
    private BigDecimal goodQty;

    /** 处理后仍不合格数量 */
    private BigDecimal badQty;

    /** 关联返工工单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long relatedReworkOrderId;

    /** 关联采购退货单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long relatedReturnDocId;

    /** 关联报废单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long relatedScrapDocId;

    /** 复检检验单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long verificationOrderId;

    /** 执行结果说明 */
    private String actionResult;

    /** 处理人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long handledBy;

    /** 处理完成时间 */
    private Date handledAt;

    /** 创建时间 */
    private Date createdAt;

    /** 更新时间 */
    private Date updatedAt;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getDispositionId()
    {
        return dispositionId;
    }

    public void setDispositionId(Long dispositionId)
    {
        this.dispositionId = dispositionId;
    }

    public String getActionNo()
    {
        return actionNo;
    }

    public void setActionNo(String actionNo)
    {
        this.actionNo = actionNo;
    }

    public String getActionStatus()
    {
        return actionStatus;
    }

    public void setActionStatus(String actionStatus)
    {
        this.actionStatus = actionStatus;
    }

    public BigDecimal getHandledQty()
    {
        return handledQty;
    }

    public void setHandledQty(BigDecimal handledQty)
    {
        this.handledQty = handledQty;
    }

    public BigDecimal getGoodQty()
    {
        return goodQty;
    }

    public void setGoodQty(BigDecimal goodQty)
    {
        this.goodQty = goodQty;
    }

    public BigDecimal getBadQty()
    {
        return badQty;
    }

    public void setBadQty(BigDecimal badQty)
    {
        this.badQty = badQty;
    }

    public Long getRelatedReworkOrderId()
    {
        return relatedReworkOrderId;
    }

    public void setRelatedReworkOrderId(Long relatedReworkOrderId)
    {
        this.relatedReworkOrderId = relatedReworkOrderId;
    }

    public Long getRelatedReturnDocId()
    {
        return relatedReturnDocId;
    }

    public void setRelatedReturnDocId(Long relatedReturnDocId)
    {
        this.relatedReturnDocId = relatedReturnDocId;
    }

    public Long getRelatedScrapDocId()
    {
        return relatedScrapDocId;
    }

    public void setRelatedScrapDocId(Long relatedScrapDocId)
    {
        this.relatedScrapDocId = relatedScrapDocId;
    }

    public Long getVerificationOrderId()
    {
        return verificationOrderId;
    }

    public void setVerificationOrderId(Long verificationOrderId)
    {
        this.verificationOrderId = verificationOrderId;
    }

    public String getActionResult()
    {
        return actionResult;
    }

    public void setActionResult(String actionResult)
    {
        this.actionResult = actionResult;
    }

    public Long getHandledBy()
    {
        return handledBy;
    }

    public void setHandledBy(Long handledBy)
    {
        this.handledBy = handledBy;
    }

    public Date getHandledAt()
    {
        return handledAt;
    }

    public void setHandledAt(Date handledAt)
    {
        this.handledAt = handledAt;
    }

    public Date getCreatedAt()
    {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt)
    {
        this.createdAt = createdAt;
    }

    public Date getUpdatedAt()
    {
        return updatedAt;
    }

    public void setUpdatedAt(Date updatedAt)
    {
        this.updatedAt = updatedAt;
    }
}
