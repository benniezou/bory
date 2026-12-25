package com.bory.eam.mold.domain;

import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 模具寿命变化台账，对应表 mold_life_record（只追加，不建更新/删除入口）
 * <p>
 * 表只有 create_time 没有 update_time/remark，因此不继承 BaseEntity；
 * 全量写入靠 Service 显式赋值，不依赖自动填充。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@TableName("mold_life_record")
public class MoldLifeRecord
{
    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 模具ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moldId;

    /** 关联使用记录ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long usageId;

    /** 幂等键：INIT:<moldId> / USAGE:<usageId> / REVERSAL:<usageId> / ADJUST:<雪花> / OUTSOURCE:<orderId>:<detailId> */
    private String idemKey;

    /** 变动类型：INITIAL/USAGE/ADJUST/REVERSAL */
    private String changeType;

    /** 来源：USAGE/MANUAL/OUTSOURCE */
    private String sourceType;

    /** 来源单号或业务引用 */
    private String sourceRef;

    /** 寿命变化量（消耗为负） */
    private BigDecimal changeQty;

    /** 变化前累计寿命 */
    private BigDecimal beforeLife;

    /** 变化后累计寿命 */
    private BigDecimal afterLife;

    /** 寿命方式：COUNTER/OUTPUT_QTY */
    private String lifeMethod;

    /** 变化原因 */
    private String reason;

    /** 操作人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long operatorId;

    /** 创建人 */
    @TableField(value = "create_by", fill = FieldFill.INSERT)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String createBy;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Date createTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

    public Long getUsageId() { return usageId; }
    public void setUsageId(Long usageId) { this.usageId = usageId; }

    public String getIdemKey() { return idemKey; }
    public void setIdemKey(String idemKey) { this.idemKey = idemKey; }

    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }

    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }

    public String getSourceRef() { return sourceRef; }
    public void setSourceRef(String sourceRef) { this.sourceRef = sourceRef; }

    public BigDecimal getChangeQty() { return changeQty; }
    public void setChangeQty(BigDecimal changeQty) { this.changeQty = changeQty; }

    public BigDecimal getBeforeLife() { return beforeLife; }
    public void setBeforeLife(BigDecimal beforeLife) { this.beforeLife = beforeLife; }

    public BigDecimal getAfterLife() { return afterLife; }
    public void setAfterLife(BigDecimal afterLife) { this.afterLife = afterLife; }

    public String getLifeMethod() { return lifeMethod; }
    public void setLifeMethod(String lifeMethod) { this.lifeMethod = lifeMethod; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }
}
