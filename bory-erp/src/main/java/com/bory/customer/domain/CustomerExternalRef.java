package com.bory.customer.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 客户外部系统映射实体，对应数据库表 customer_external_ref
 * <p>
 * 用于 CNERP 等来源系统的客户主键对齐（source_system + external_id 全局唯一，
 * 由生成列 uk_ext_system_id 兜底）。本期只读展示，不开放维护入口。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("customer_external_ref")
public class CustomerExternalRef extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 客户ID，关联 customer.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long customerId;

    /** 来源系统：CNERP/CRM/OTHER */
    @NotBlank(message = "来源系统不能为空")
    @Size(max = 32, message = "来源系统长度不能超过32个字符")
    private String sourceSystem;

    /** 来源系统主键 */
    @NotBlank(message = "来源系统主键不能为空")
    @Size(max = 64, message = "来源系统主键长度不能超过64个字符")
    private String externalId;

    /** 来源系统编码 */
    @Size(max = 64, message = "来源系统编码长度不能超过64个字符")
    private String externalCode;

    /** 删除标志：0存在，2删除 */
    @TableField("del_flag")
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }

    public String getExternalId() { return externalId; }
    public void setExternalId(String externalId) { this.externalId = externalId; }

    public String getExternalCode() { return externalCode; }
    public void setExternalCode(String externalCode) { this.externalCode = externalCode; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("customerId", getCustomerId())
                .append("sourceSystem", getSourceSystem())
                .append("externalId", getExternalId())
                .append("externalCode", getExternalCode())
                .toString();
    }
}
