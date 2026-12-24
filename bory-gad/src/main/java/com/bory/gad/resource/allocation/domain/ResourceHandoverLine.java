package com.bory.gad.resource.allocation.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * GAD办公资源交接明细（gad_resource_handover_line）。
 */
@TableName("gad_resource_handover_line")
public class ResourceHandoverLine implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("handover_id")
    private Long handoverId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField("resource_id")
    private Long resourceId;

    @TableField("allocation_id")
    private Long allocationId;

    @TableField("handover_qty")
    private BigDecimal handoverQty;

    @TableField("before_status")
    private String beforeStatus;

    @TableField("after_status")
    private String afterStatus;

    @TableField("condition_note")
    private String conditionNote;

    @TableField("receiver_confirmed")
    private Integer receiverConfirmed;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getHandoverId() { return handoverId; }
    public void setHandoverId(Long handoverId) { this.handoverId = handoverId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
    public Long getAllocationId() { return allocationId; }
    public void setAllocationId(Long allocationId) { this.allocationId = allocationId; }
    public BigDecimal getHandoverQty() { return handoverQty; }
    public void setHandoverQty(BigDecimal handoverQty) { this.handoverQty = handoverQty; }
    public String getBeforeStatus() { return beforeStatus; }
    public void setBeforeStatus(String beforeStatus) { this.beforeStatus = beforeStatus; }
    public String getAfterStatus() { return afterStatus; }
    public void setAfterStatus(String afterStatus) { this.afterStatus = afterStatus; }
    public String getConditionNote() { return conditionNote; }
    public void setConditionNote(String conditionNote) { this.conditionNote = conditionNote; }
    public Integer getReceiverConfirmed() { return receiverConfirmed; }
    public void setReceiverConfirmed(Integer receiverConfirmed) { this.receiverConfirmed = receiverConfirmed; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
