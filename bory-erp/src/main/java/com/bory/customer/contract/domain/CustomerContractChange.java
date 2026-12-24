package com.bory.customer.contract.domain;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 客户合约变更记录，对应数据库表 customer_contract_change
 * <p>
 * 由 CustomerContractServiceImpl 在创建/修改/激活/终止/删除/系统过期时自动写入，业务侧只读。
 * before_data/after_data 为 JSON 快照，用于回溯「改了什么」，不参与业务计算；
 * 合约删除后记录仍保留，审计链不随业务数据清理。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("customer_contract_change")
public class CustomerContractChange extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 合约主ID（customer_contract.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long contractId;

    /** 系统合约号快照（customer_contract.system_code，冗余免 join） */
    private String contractCode;

    /** 合约明细ID（明细级变更记录，主档级为空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long lineId;

    /** 明细行号快照（10/20/30，主档级为空） */
    private Integer lineNo;

    /** 变更类型：CREATE/UPDATE/ACTIVATE/TERMINATE/EXPIRE/DELETE（字典 erp_contract_change_type） */
    private String changeType;

    /** 变更前合约状态（状态类变更必填） */
    private String beforeStatus;

    /** 变更后合约状态（状态类变更必填） */
    private String afterStatus;

    /** 变更前数据快照（JSON） */
    private String beforeData;

    /** 变更后数据快照（JSON） */
    private String afterData;

    /** 变更摘要（人可读） */
    private String changeSummary;

    /** 变更原因 */
    private String changeReason;

    /** 操作人登录名（业务口径，独立于审计列） */
    private String operator;

    /** 操作时间（时间线排序依据） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date operateTime;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }

    public String getContractCode() { return contractCode; }
    public void setContractCode(String contractCode) { this.contractCode = contractCode; }

    public Long getLineId() { return lineId; }
    public void setLineId(Long lineId) { this.lineId = lineId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }

    public String getBeforeStatus() { return beforeStatus; }
    public void setBeforeStatus(String beforeStatus) { this.beforeStatus = beforeStatus; }

    public String getAfterStatus() { return afterStatus; }
    public void setAfterStatus(String afterStatus) { this.afterStatus = afterStatus; }

    public String getBeforeData() { return beforeData; }
    public void setBeforeData(String beforeData) { this.beforeData = beforeData; }

    public String getAfterData() { return afterData; }
    public void setAfterData(String afterData) { this.afterData = afterData; }

    public String getChangeSummary() { return changeSummary; }
    public void setChangeSummary(String changeSummary) { this.changeSummary = changeSummary; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }

    public Date getOperateTime() { return operateTime; }
    public void setOperateTime(Date operateTime) { this.operateTime = operateTime; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
