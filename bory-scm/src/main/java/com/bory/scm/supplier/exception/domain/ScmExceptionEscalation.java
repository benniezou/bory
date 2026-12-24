package com.bory.scm.supplier.exception.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_exception_escalation")
public class ScmExceptionEscalation implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long exceptionId;
    private Integer escalationRound;
    private String previousSeverity;
    private String newSeverity;
    private String escalationReason;
    private String escalationType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long escalatedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime escalatedAt;
    private String notificationStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getExceptionId() { return exceptionId; }
    public void setExceptionId(Long exceptionId) { this.exceptionId = exceptionId; }
    public Integer getEscalationRound() { return escalationRound; }
    public void setEscalationRound(Integer escalationRound) { this.escalationRound = escalationRound; }
    public String getPreviousSeverity() { return previousSeverity; }
    public void setPreviousSeverity(String previousSeverity) { this.previousSeverity = previousSeverity; }
    public String getNewSeverity() { return newSeverity; }
    public void setNewSeverity(String newSeverity) { this.newSeverity = newSeverity; }
    public String getEscalationReason() { return escalationReason; }
    public void setEscalationReason(String escalationReason) { this.escalationReason = escalationReason; }
    public String getEscalationType() { return escalationType; }
    public void setEscalationType(String escalationType) { this.escalationType = escalationType; }
    public Long getEscalatedBy() { return escalatedBy; }
    public void setEscalatedBy(Long escalatedBy) { this.escalatedBy = escalatedBy; }
    public LocalDateTime getEscalatedAt() { return escalatedAt; }
    public void setEscalatedAt(LocalDateTime escalatedAt) { this.escalatedAt = escalatedAt; }
    public String getNotificationStatus() { return notificationStatus; }
    public void setNotificationStatus(String notificationStatus) { this.notificationStatus = notificationStatus; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
