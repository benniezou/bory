package com.bory.mes.production.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 生产工单与 MRP 生产建议关联，对应表 production_order_mrp_rel
 * <p>
 * 合单下推时一条工单可以并入多条生产建议，suggestion_id 建唯一键，
 * 同一建议不可能被两张工单重复消费；工单侧 mr_suggestion_id 只记主建议。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
@TableName("production_order_mrp_rel")
public class ProductionOrderMrpRel
{
    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 生产工单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderId;

    /** 生产工单号 */
    private String orderNo;

    /** MRP运算批次ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planRunId;

    /** MRP批次号 */
    private String mrpBatchNo;

    /** 生产建议ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long suggestionId;

    /** 生产建议号 */
    private String suggestionNo;

    /** BOM层级 */
    private Integer bomLevel;

    /** 并入本工单的建议数量 */
    private BigDecimal suggestedQty;

    /** 下推幂等键 */
    private String idempotencyKey;

    /** 创建者 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String createBy;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private LocalDateTime createTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }

    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }

    public Long getPlanRunId() { return planRunId; }
    public void setPlanRunId(Long planRunId) { this.planRunId = planRunId; }

    public String getMrpBatchNo() { return mrpBatchNo; }
    public void setMrpBatchNo(String mrpBatchNo) { this.mrpBatchNo = mrpBatchNo; }

    public Long getSuggestionId() { return suggestionId; }
    public void setSuggestionId(Long suggestionId) { this.suggestionId = suggestionId; }

    public String getSuggestionNo() { return suggestionNo; }
    public void setSuggestionNo(String suggestionNo) { this.suggestionNo = suggestionNo; }

    public Integer getBomLevel() { return bomLevel; }
    public void setBomLevel(Integer bomLevel) { this.bomLevel = bomLevel; }

    public BigDecimal getSuggestedQty() { return suggestedQty; }
    public void setSuggestedQty(BigDecimal suggestedQty) { this.suggestedQty = suggestedQty; }

    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}
