package com.bory.purchase.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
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
 * 采购单据审批留痕，对应数据库表 purchase_approval_record
 * <p>
 * 采购订单（doc_type=PO）与采购申请（doc_type=PR）的每次审批动作（APPROVE 通过 /
 * REJECT 驳回 / WITHDRAW 撤销 / CLOSE 关闭）都追加一条流水，记录动作前后状态、
 * 操作人与审批意见，单据主表的 approved_by/approved_time/audit_opinion 只是
 * 「最近一次」的便捷快照，追溯以本表为准。
 * from_status/to_status 的状态维度由 action 决定：审批三动作对应 audit_status
 * （字典 erp_doc_audit_status），CLOSE 对应单据状态（PO 为 erp_po_status、
 * PR 为 erp_pr_status）的关闭值 3。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@TableName("purchase_approval_record")
public class PurchaseApprovalRecord extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 单据类型：PO 采购订单 / PR 采购申请 */
    private String docType;

    /** 单据ID（purchase_order.id 或 purchase_requisition.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long docId;

    /** 单据号快照（动作发生时刻的单号） */
    private String docNo;

    /** 动作：字典 erp_purchase_approval_action（APPROVE 通过 / REJECT 驳回 / WITHDRAW 撤销 / CLOSE 关闭） */
    private String action;

    /** 动作前状态（维度随 action，见类注释） */
    private String fromStatus;

    /** 动作后状态（维度随 action，见类注释） */
    private String toStatus;

    /** 操作人用户名（登录名，与销售单 approved_by 口径一致） */
    private String operatorName;

    /** 审批意见（驳回必填；其余动作可空，服务端补默认文案） */
    private String opinion;

    /** 动作时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actionTime;

    /** 删除标志（0存在 2删除）：流水只追加不删，保留列与全库口径一致 */
    @TableLogic
    private String delFlag;

    /** 申请人用户名，查询时回填（不落库） */
    @TableField(exist = false)
    private String applicantName;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getDocType() { return docType; }
    public void setDocType(String docType) { this.docType = docType; }

    public Long getDocId() { return docId; }
    public void setDocId(Long docId) { this.docId = docId; }

    public String getDocNo() { return docNo; }
    public void setDocNo(String docNo) { this.docNo = docNo; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public String getFromStatus() { return fromStatus; }
    public void setFromStatus(String fromStatus) { this.fromStatus = fromStatus; }

    public String getToStatus() { return toStatus; }
    public void setToStatus(String toStatus) { this.toStatus = toStatus; }

    public String getOperatorName() { return operatorName; }
    public void setOperatorName(String operatorName) { this.operatorName = operatorName; }

    public String getOpinion() { return opinion; }
    public void setOpinion(String opinion) { this.opinion = opinion; }

    public LocalDateTime getActionTime() { return actionTime; }
    public void setActionTime(LocalDateTime actionTime) { this.actionTime = actionTime; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public String getApplicantName() { return applicantName; }
    public void setApplicantName(String applicantName) { this.applicantName = applicantName; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("docType", getDocType())
                .append("docId", getDocId())
                .append("docNo", getDocNo())
                .append("action", getAction())
                .append("fromStatus", getFromStatus())
                .append("toStatus", getToStatus())
                .append("operatorName", getOperatorName())
                .append("opinion", getOpinion())
                .append("actionTime", getActionTime())
                .append("createBy", getCreateBy())
                .append("createTime", getGmtCreate())
                .toString();
    }
}
