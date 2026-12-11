package com.bory.customer.domain;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 客户变更审计日志实体，对应数据库表 customer_change_log
 * <p>
 * 只增不改：库端触发器禁止 UPDATE / DELETE，修正历史只能改代码不能改库。
 * 快照字段存 JSON 文本，敏感信息（手机号、银行账号）在写入前已掩码。
 * 本表不继承 BaseEntity（没有 update_by / update_time / remark 语义）。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("customer_change_log")
public class CustomerChangeLog
{
    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 客户ID，关联 customer.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long customerId;

    /** 客户编码快照（客户删除后仍可追溯） */
    private String customerCode;

    /** 模块：MASTER/CONTACT/ADDRESS/BANK/OWNER/TAG */
    private String moduleType;

    /** 操作：CREATE/UPDATE/DELETE/ASSIGN/DEFAULT/STATUS 等 */
    private String operationType;

    /** 变更前快照（JSON，敏感字段已掩码） */
    private String beforeSnapshot;

    /** 变更后快照（JSON，敏感字段已掩码） */
    private String afterSnapshot;

    /** 变更原因 */
    private String changeReason;

    /** 操作人账号 */
    private String operator;

    /** 操作时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date operateTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public String getCustomerCode() { return customerCode; }
    public void setCustomerCode(String customerCode) { this.customerCode = customerCode; }

    public String getModuleType() { return moduleType; }
    public void setModuleType(String moduleType) { this.moduleType = moduleType; }

    public String getOperationType() { return operationType; }
    public void setOperationType(String operationType) { this.operationType = operationType; }

    public String getBeforeSnapshot() { return beforeSnapshot; }
    public void setBeforeSnapshot(String beforeSnapshot) { this.beforeSnapshot = beforeSnapshot; }

    public String getAfterSnapshot() { return afterSnapshot; }
    public void setAfterSnapshot(String afterSnapshot) { this.afterSnapshot = afterSnapshot; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }

    public Date getOperateTime() { return operateTime; }
    public void setOperateTime(Date operateTime) { this.operateTime = operateTime; }
}
