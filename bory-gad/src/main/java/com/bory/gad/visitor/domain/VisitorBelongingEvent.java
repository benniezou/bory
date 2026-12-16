package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 访客携带物品出入核对记录（表 gad_visitor_belonging_event，追加式，无 version/del_flag）。
 */
@TableName("gad_visitor_belonging_event")
public class VisitorBelongingEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String EVENT_ENTRY = "ENTRY";

    public static final String EVENT_EXIT = "EXIT";

    public static final String RESULT_MATCHED = "MATCHED";

    public static final String RESULT_DIFFERENT = "DIFFERENT";

    public static final String RESULT_EXCEPTION = "EXCEPTION";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("belonging_id")
    private Long belongingId;

    @TableField("event_type")
    private String eventType;

    @TableField("event_at")
    private LocalDateTime eventAt;

    @TableField("quantity")
    private BigDecimal quantity;

    @TableField("checked_by")
    private Long checkedBy;

    @TableField("check_result")
    private String checkResult;

    @TableField("difference_note")
    private String differenceNote;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getBelongingId() { return belongingId; }
    public void setBelongingId(Long belongingId) { this.belongingId = belongingId; }
    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public LocalDateTime getEventAt() { return eventAt; }
    public void setEventAt(LocalDateTime eventAt) { this.eventAt = eventAt; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public Long getCheckedBy() { return checkedBy; }
    public void setCheckedBy(Long checkedBy) { this.checkedBy = checkedBy; }
    public String getCheckResult() { return checkResult; }
    public void setCheckResult(String checkResult) { this.checkResult = checkResult; }
    public String getDifferenceNote() { return differenceNote; }
    public void setDifferenceNote(String differenceNote) { this.differenceNote = differenceNote; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
