package com.bory.purchase.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 采购申请主表，对应数据库表 purchase_requisition
 * <p>
 * 采购申请是「需求 → 订单」的起点：审批通过（audit_status=2）后才允许转采购订单，
 * 转单只消化明细的剩余可转数量（apply_qty - ordered_qty），因此一张申请可以多次部分转单。
 * 主键是雪花 ID，单号 pr_no 由编码中心按 PURCHASE_REQUISITION 规则发号，不接受前端传入。
 * 删除是逻辑删除（del_flag：0 存在 / 2 删除），与全局配置口径一致。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("purchase_requisition")
public class PurchaseRequisition extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 采购申请单号：服务端按 PURCHASE_REQUISITION 规则发号，新增时忽略入参，修改时不可变更 */
    private String prNo;

    /** 申请部门ID */
    private Long reqDeptId;

    /** 申请人用户ID */
    private Long applicantUserId;

    /** 申请日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    @NotNull(message = "申请日期不能为空")
    private LocalDate applyDate;

    /** 期望到货日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    @NotNull(message = "期望到货日期不能为空")
    private LocalDate requiredDate;

    /** 来源类型：取字典 erp_pr_source_type（1手工申请 2BOM需求试算 3补货预警） */
    private String sourceType;

    /** 来源单据号（如 BOM 单号、计划单号） */
    private String sourceRefNo;

    /** 审批状态：取字典 erp_doc_audit_status（0草稿 1审批中 2已通过 3已驳回） */
    private String auditStatus;

    /** 单据状态：取字典 erp_pr_status（0待处理 1部分转单 2已转订单 3已关闭） */
    private String prStatus;

    /** 审批人用户名：审批通过时服务端写入，撤销回草稿时清空；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String approvedBy;

    /** 最近一次审批通过时间：服务端写入，入参只读 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private LocalDateTime approvedTime;

    /** 最近一次审批动作的意见（驳回必填原因；通过/撤销为空时服务端补默认文案）；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String auditOpinion;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 申请明细行，非数据库字段 */
    @TableField(exist = false)
    @Valid
    @NotEmpty(message = "采购申请至少需要一条明细")
    private List<PurchaseRequisitionItem> items;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getPrNo() { return prNo; }
    public void setPrNo(String prNo) { this.prNo = prNo; }

    public Long getReqDeptId() { return reqDeptId; }
    public void setReqDeptId(Long reqDeptId) { this.reqDeptId = reqDeptId; }

    public Long getApplicantUserId() { return applicantUserId; }
    public void setApplicantUserId(Long applicantUserId) { this.applicantUserId = applicantUserId; }

    public LocalDate getApplyDate() { return applyDate; }
    public void setApplyDate(LocalDate applyDate) { this.applyDate = applyDate; }

    public LocalDate getRequiredDate() { return requiredDate; }
    public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }

    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }

    public String getSourceRefNo() { return sourceRefNo; }
    public void setSourceRefNo(String sourceRefNo) { this.sourceRefNo = sourceRefNo; }

    public String getAuditStatus() { return auditStatus; }
    public void setAuditStatus(String auditStatus) { this.auditStatus = auditStatus; }

    public String getPrStatus() { return prStatus; }
    public void setPrStatus(String prStatus) { this.prStatus = prStatus; }

    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }

    public LocalDateTime getApprovedTime() { return approvedTime; }
    public void setApprovedTime(LocalDateTime approvedTime) { this.approvedTime = approvedTime; }

    public String getAuditOpinion() { return auditOpinion; }
    public void setAuditOpinion(String auditOpinion) { this.auditOpinion = auditOpinion; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public List<PurchaseRequisitionItem> getItems() { return items; }
    public void setItems(List<PurchaseRequisitionItem> items) { this.items = items; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("prNo", getPrNo())
                .append("reqDeptId", getReqDeptId())
                .append("applicantUserId", getApplicantUserId())
                .append("applyDate", getApplyDate())
                .append("requiredDate", getRequiredDate())
                .append("sourceType", getSourceType())
                .append("sourceRefNo", getSourceRefNo())
                .append("auditStatus", getAuditStatus())
                .append("prStatus", getPrStatus())
                .append("approvedBy", getApprovedBy())
                .append("approvedTime", getApprovedTime())
                .append("auditOpinion", getAuditOpinion())
                .append("delFlag", getDelFlag())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
