package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD 访客档案合并留痕（表 gad_visitor_merge_log，追加式，不可删）。
 */
@TableName("gad_visitor_merge_log")
public class VisitorMergeLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("from_visitor_id")
    private Long fromVisitorId;

    @TableField("to_visitor_id")
    private Long toVisitorId;

    @TableField("merge_reason")
    private String mergeReason;

    @TableField("operator_id")
    private Long operatorId;

    @TableField("merged_at")
    private LocalDateTime mergedAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getFromVisitorId() { return fromVisitorId; }
    public void setFromVisitorId(Long fromVisitorId) { this.fromVisitorId = fromVisitorId; }
    public Long getToVisitorId() { return toVisitorId; }
    public void setToVisitorId(Long toVisitorId) { this.toVisitorId = toVisitorId; }
    public String getMergeReason() { return mergeReason; }
    public void setMergeReason(String mergeReason) { this.mergeReason = mergeReason; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public LocalDateTime getMergedAt() { return mergedAt; }
    public void setMergedAt(LocalDateTime mergedAt) { this.mergedAt = mergedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
