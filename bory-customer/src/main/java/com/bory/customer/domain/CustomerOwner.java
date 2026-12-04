package com.bory.customer.domain;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 客户负责人履历实体，对应数据库表 customer_owner
 * <p>
 * customer.owner_user_id 只保留当前负责人，本表按时间累计移交履历：
 * is_current = 1 表示在任，同一客户仅允许一条在任记录（生成列 uk_owner_current 兜底），
 * 移交时先把旧记录置 0 并写 end_time / handover_reason，再插入新纪录。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("customer_owner")
public class CustomerOwner extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 客户ID，关联 customer.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long customerId;

    /** 负责人用户ID，关联 sys_user.user_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerUserId;

    /** 负责人姓名快照 */
    @Size(max = 64, message = "负责人姓名长度不能超过64个字符")
    private String ownerUserName;

    /** 负责人部门快照 */
    @Size(max = 80, message = "负责人部门长度不能超过80个字符")
    private String ownerDeptName;

    /** 是否在任：0否，1是 */
    @Pattern(regexp = "[01]", message = "是否在任只能是0（否）或1（是）")
    private String isCurrent;

    /** 接任时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date startTime;

    /** 移交时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date endTime;

    /** 移交给出原因 */
    @Size(max = 255, message = "移交原因长度不能超过255个字符")
    private String handoverReason;

    /** 删除标志：0存在，2删除 */
    @TableField("del_flag")
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public Long getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(Long ownerUserId) { this.ownerUserId = ownerUserId; }

    public String getOwnerUserName() { return ownerUserName; }
    public void setOwnerUserName(String ownerUserName) { this.ownerUserName = ownerUserName; }

    public String getOwnerDeptName() { return ownerDeptName; }
    public void setOwnerDeptName(String ownerDeptName) { this.ownerDeptName = ownerDeptName; }

    public String getIsCurrent() { return isCurrent; }
    public void setIsCurrent(String isCurrent) { this.isCurrent = isCurrent; }

    public Date getStartTime() { return startTime; }
    public void setStartTime(Date startTime) { this.startTime = startTime; }

    public Date getEndTime() { return endTime; }
    public void setEndTime(Date endTime) { this.endTime = endTime; }

    public String getHandoverReason() { return handoverReason; }
    public void setHandoverReason(String handoverReason) { this.handoverReason = handoverReason; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("customerId", getCustomerId())
                .append("ownerUserId", getOwnerUserId())
                .append("ownerUserName", getOwnerUserName())
                .append("ownerDeptName", getOwnerDeptName())
                .append("isCurrent", getIsCurrent())
                .append("startTime", getStartTime())
                .append("endTime", getEndTime())
                .append("handoverReason", getHandoverReason())
                .toString();
    }
}
