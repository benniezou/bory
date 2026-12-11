package com.bory.pmc.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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
 * PMC MPS 与需求明细的挂钩关系（pegging），对应表 pmc_mps_demand_rel
 * <p>
 * 回答「这批计划量是为哪张订单排的」，支撑订单交付跟踪与变更影响分析。
 * 无 del_flag / 无 remark：MPS 重算时按 mpsLineId 整批物理替换，与 production_order_mrp_rel 同口径，
 * 因此本类不继承 BaseEntity（表里没有 remark/update_* 列，继承会写出不存在的列）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("pmc_mps_demand_rel")
public class PmcMpsDemandRel
{
    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** MPS明细行ID（pmc_mps_line.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long mpsLineId;

    /** 需求明细行ID（pmc_demand_line.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long demandLineId;

    /** 本MPS行分配给该需求行的数量 */
    private BigDecimal allocatedQty;

    /** 创建者 */
    @TableField(value = "create_by", fill = FieldFill.INSERT)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String createBy;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(value = "update_by", fill = FieldFill.INSERT_UPDATE)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String updateBy;

    /** 更新时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMpsLineId() { return mpsLineId; }
    public void setMpsLineId(Long mpsLineId) { this.mpsLineId = mpsLineId; }

    public Long getDemandLineId() { return demandLineId; }
    public void setDemandLineId(Long demandLineId) { this.demandLineId = demandLineId; }

    public BigDecimal getAllocatedQty() { return allocatedQty; }
    public void setAllocatedQty(BigDecimal allocatedQty) { this.allocatedQty = allocatedQty; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }

    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
