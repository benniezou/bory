package com.bory.purchase.domain;

import java.time.LocalDate;
import java.util.Date;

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
 * 合约变更记录，对应数据库表 agreement_change
 * <p>
 * 状态流转（提交/批准/生效/暂停/终止）与条款、物料范围、付款条件变更都写一条留痕，
 * 单号由编码中心 AGREEMENT_CHANGE 规则发号。before_data/after_data 存 JSON 文本，
 * 用于回溯「改了什么」，不参与业务计算。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("agreement_change")
public class AgreementChange extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 变更单号：服务端按 AGREEMENT_CHANGE 规则发号 */
    private String changeNo;

    /** 厂商合约ID */
    private Long agreementId;

    /** 变更类型：字典 erp_agreement_change_type */
    private String changeType;

    /** 变更前数据快照（JSON） */
    private String beforeData;

    /** 变更后数据快照（JSON） */
    private String afterData;

    /** 变更原因 */
    private String changeReason;

    /** 变更状态：DRAFT/PENDING_APPROVAL/APPROVED/REJECTED */
    private String status;

    /** 申请人用户ID */
    private Long applyBy;

    /** 申请时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date applyTime;

    /** 审核人用户ID */
    private Long approveBy;

    /** 审核时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date approveTime;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 合约编号，查询时回填 */
    @TableField(exist = false)
    private String agreementNo;

    /** 合约名称，查询时回填 */
    @TableField(exist = false)
    private String agreementName;

    /** 合约生效日期（冗余展示），查询时回填 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(exist = false)
    private LocalDate agreementEffectiveDate;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getChangeNo() { return changeNo; }
    public void setChangeNo(String changeNo) { this.changeNo = changeNo; }

    public Long getAgreementId() { return agreementId; }
    public void setAgreementId(Long agreementId) { this.agreementId = agreementId; }

    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }

    public String getBeforeData() { return beforeData; }
    public void setBeforeData(String beforeData) { this.beforeData = beforeData; }

    public String getAfterData() { return afterData; }
    public void setAfterData(String afterData) { this.afterData = afterData; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getApplyBy() { return applyBy; }
    public void setApplyBy(Long applyBy) { this.applyBy = applyBy; }

    public Date getApplyTime() { return applyTime; }
    public void setApplyTime(Date applyTime) { this.applyTime = applyTime; }

    public Long getApproveBy() { return approveBy; }
    public void setApproveBy(Long approveBy) { this.approveBy = approveBy; }

    public Date getApproveTime() { return approveTime; }
    public void setApproveTime(Date approveTime) { this.approveTime = approveTime; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public String getAgreementNo() { return agreementNo; }
    public void setAgreementNo(String agreementNo) { this.agreementNo = agreementNo; }

    public String getAgreementName() { return agreementName; }
    public void setAgreementName(String agreementName) { this.agreementName = agreementName; }

    public LocalDate getAgreementEffectiveDate() { return agreementEffectiveDate; }
    public void setAgreementEffectiveDate(LocalDate agreementEffectiveDate) { this.agreementEffectiveDate = agreementEffectiveDate; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("changeNo", getChangeNo())
                .append("agreementId", getAgreementId())
                .append("changeType", getChangeType())
                .append("status", getStatus())
                .toString();
    }
}
