package com.bory.pmc.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 计划变更单，对应表 pmc_change_order
 * <p>
 * 已发布的排程/MPS 不允许界面直接改字段，必须走变更单：审核通过（auditStatus=APPROVED）
 * 才允许生效（effectStatus），生效动作逐行写 pmc_change_line.applied_flag，
 * 部分失败时 effectStatus=FAILED + effectMessage 说明是哪行。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("pmc_change_order")
public class PmcChangeOrder extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 变更单号（CHG-YYYYMM-XXXXX，编码中心 PMC_CHANGE 发号） */
    private String changeNo;

    /** 变更类型：字典 erp_pmc_change_type（MPS/SCHEDULE/QTY/DATE/CANCEL） */
    private String changeType;

    /** 被变更对象类型：MPS_PLAN/MPS_LINE/SCHEDULE_TASK */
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

    /** 审核状态：字典 erp_pmc_audit_status（DRAFT/PENDING/APPROVED/REJECTED） */
    private String auditStatus;

    /** 审核人 */
    private String auditBy;

    /** 审核时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime auditTime;

    /** 审核意见 */
    private String auditRemark;

    /** 生效状态：字典 erp_pmc_effect_status（PENDING/APPLIED/FAILED） */
    private String effectStatus;

    /** 生效时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime effectTime;

    /** 生效结果说明 */
    private String effectMessage;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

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

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
