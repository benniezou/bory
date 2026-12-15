package com.bory.purchase.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 采购订单变更单，对应数据库表 purchase_order_change
 * <p>
 * 已审批生效的订单不允许再走普通编辑（updateOrder 仍只放行草稿/已驳回），
 * 变更必须提交变更单：提交时冻结变更前/变更后订单快照 JSON 与变更原因，不动订单；
 * 审批通过后才按 after_data 快照回写订单头与明细（行明细按 ID 增量协调），
 * 并在本表留下审批人/时间/意见作为变更历史；驳回不改订单。
 * </p>
 *
 * @author bory
 * @date 2026-12-15
 */
@TableName("purchase_order_change")
public class PurchaseOrderChange extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 变更单号：订单号 + "-C" + 两位序号，唯一键兜底并发重复 */
    private String changeNo;

    /** 采购订单ID（purchase_order.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long poId;

    /** 采购订单号快照（申请时刻） */
    private String poNo;

    /** 申请时刻订单版本号：审批通过时比对，订单已被其它变更改动则拒绝套用旧快照 */
    private Integer poVersion;

    /** 变更类型：字典 erp_purchase_order_change_type（QTY/DELIVERY/PRICE/ITEMS/MIXED） */
    private String changeType;

    /** 变更原因 */
    private String changeReason;

    /** 变更前订单快照（JSON：订单头 + 明细） */
    private String beforeData;

    /** 变更后订单快照（JSON：目标订单头 + 明细，审批通过后按此回写） */
    private String afterData;

    /** 审批状态：取字典 erp_doc_audit_status（1审批中 2已生效 3已驳回） */
    private String auditStatus;

    /** 申请人用户名（登录名） */
    private String applyBy;

    /** 申请时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime applyTime;

    /** 审批人用户名（登录名） */
    private String approveBy;

    /** 审批时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime approveTime;

    /** 审批意见（驳回必填；通过可空，服务端补默认文案） */
    private String approveOpinion;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getChangeNo() { return changeNo; }
    public void setChangeNo(String changeNo) { this.changeNo = changeNo; }

    public Long getPoId() { return poId; }
    public void setPoId(Long poId) { this.poId = poId; }

    public String getPoNo() { return poNo; }
    public void setPoNo(String poNo) { this.poNo = poNo; }

    public Integer getPoVersion() { return poVersion; }
    public void setPoVersion(Integer poVersion) { this.poVersion = poVersion; }

    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    public String getBeforeData() { return beforeData; }
    public void setBeforeData(String beforeData) { this.beforeData = beforeData; }

    public String getAfterData() { return afterData; }
    public void setAfterData(String afterData) { this.afterData = afterData; }

    public String getAuditStatus() { return auditStatus; }
    public void setAuditStatus(String auditStatus) { this.auditStatus = auditStatus; }

    public String getApplyBy() { return applyBy; }
    public void setApplyBy(String applyBy) { this.applyBy = applyBy; }

    public LocalDateTime getApplyTime() { return applyTime; }
    public void setApplyTime(LocalDateTime applyTime) { this.applyTime = applyTime; }

    public String getApproveBy() { return approveBy; }
    public void setApproveBy(String approveBy) { this.approveBy = approveBy; }

    public LocalDateTime getApproveTime() { return approveTime; }
    public void setApproveTime(LocalDateTime approveTime) { this.approveTime = approveTime; }

    public String getApproveOpinion() { return approveOpinion; }
    public void setApproveOpinion(String approveOpinion) { this.approveOpinion = approveOpinion; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("changeNo", getChangeNo())
                .append("poId", getPoId())
                .append("poNo", getPoNo())
                .append("poVersion", getPoVersion())
                .append("changeType", getChangeType())
                .append("changeReason", getChangeReason())
                .append("auditStatus", getAuditStatus())
                .append("applyBy", getApplyBy())
                .append("applyTime", getApplyTime())
                .append("approveBy", getApproveBy())
                .append("approveTime", getApproveTime())
                .append("approveOpinion", getApproveOpinion())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
