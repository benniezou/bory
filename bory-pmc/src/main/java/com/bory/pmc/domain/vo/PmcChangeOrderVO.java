package com.bory.pmc.domain.vo;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 计划变更单视图（列表/详情返回）。
 * <p>
 * lineCount 列表页由 pmc_change_line 批量聚合回填；详情接口额外挂 lines（含 old/new 值与逐行生效结果）。
 * 统计不落列，避免与行数据漂移。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcChangeOrderVO
{
    /** 变更单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 变更单号（CHG-YYYYMM-XXXXX） */
    private String changeNo;

    /** 变更类型：MPS/SCHEDULE/QTY/DATE/CANCEL（字典 erp_pmc_change_type） */
    private String changeType;

    /** 被变更对象类型：MPS_LINE/SCHEDULE_TASK */
    private String sourceDocType;

    /** 被变更对象ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceDocId;

    /** 被变更对象单号快照 */
    private String sourceDocNo;

    /** 变更原因 */
    private String changeReason;

    /** 申请人 */
    private String applyBy;

    /** 申请时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime applyTime;

    /** 审核状态：DRAFT/PENDING/APPROVED/REJECTED */
    private String auditStatus;

    /** 审核人 */
    private String auditBy;

    /** 审核时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime auditTime;

    /** 审核意见 */
    private String auditRemark;

    /** 生效状态：PENDING/APPLIED/FAILED */
    private String effectStatus;

    /** 生效时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime effectTime;

    /** 生效结果说明 */
    private String effectMessage;

    /** 备注 */
    private String remark;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime gmtCreate;

    /** 更新时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime gmtModified;

    /** 明细行数（列表页批量聚合回填） */
    private Integer lineCount;

    /** 明细行（仅详情接口返回） */
    private List<PmcChangeLineVO> lines;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getChangeNo() { return changeNo; }
    public void setChangeNo(String changeNo) { this.changeNo = changeNo; }

    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }

    public String getSourceDocType() { return sourceDocType; }
    public void setSourceDocType(String sourceDocType) { this.sourceDocType = sourceDocType; }

    public Long getSourceDocId() { return sourceDocId; }
    public void setSourceDocId(Long sourceDocId) { this.sourceDocId = sourceDocId; }

    public String getSourceDocNo() { return sourceDocNo; }
    public void setSourceDocNo(String sourceDocNo) { this.sourceDocNo = sourceDocNo; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    public String getApplyBy() { return applyBy; }
    public void setApplyBy(String applyBy) { this.applyBy = applyBy; }

    public LocalDateTime getApplyTime() { return applyTime; }
    public void setApplyTime(LocalDateTime applyTime) { this.applyTime = applyTime; }

    public String getAuditStatus() { return auditStatus; }
    public void setAuditStatus(String auditStatus) { this.auditStatus = auditStatus; }

    public String getAuditBy() { return auditBy; }
    public void setAuditBy(String auditBy) { this.auditBy = auditBy; }

    public LocalDateTime getAuditTime() { return auditTime; }
    public void setAuditTime(LocalDateTime auditTime) { this.auditTime = auditTime; }

    public String getAuditRemark() { return auditRemark; }
    public void setAuditRemark(String auditRemark) { this.auditRemark = auditRemark; }

    public String getEffectStatus() { return effectStatus; }
    public void setEffectStatus(String effectStatus) { this.effectStatus = effectStatus; }

    public LocalDateTime getEffectTime() { return effectTime; }
    public void setEffectTime(LocalDateTime effectTime) { this.effectTime = effectTime; }

    public String getEffectMessage() { return effectMessage; }
    public void setEffectMessage(String effectMessage) { this.effectMessage = effectMessage; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public LocalDateTime getGmtCreate() { return gmtCreate; }
    public void setGmtCreate(LocalDateTime gmtCreate) { this.gmtCreate = gmtCreate; }

    public LocalDateTime getGmtModified() { return gmtModified; }
    public void setGmtModified(LocalDateTime gmtModified) { this.gmtModified = gmtModified; }

    public Integer getLineCount() { return lineCount; }
    public void setLineCount(Integer lineCount) { this.lineCount = lineCount; }

    public List<PmcChangeLineVO> getLines() { return lines; }
    public void setLines(List<PmcChangeLineVO> lines) { this.lines = lines; }
}
