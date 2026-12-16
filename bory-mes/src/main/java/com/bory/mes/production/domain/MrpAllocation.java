package com.bory.mes.production.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * MRP 分配明细，对应数据库表 mrp_allocation
 * <p>
 * 一行 = 某需求行从某供应池行分到的数量。需求按需求日期升序、供应按可用日期
 * 升序贪心消耗；同一物料的供应池在整批运算内全局共享，跨层也不会重复使用。
 * 快照表不建 del_flag，按批次物理删除重建。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("mrp_allocation")
public class MrpAllocation extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 运算批次ID（mrp_plan_run.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planRunId;

    /** 需求行ID（mrp_requirement.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long requirementId;

    /** 供应池行ID（mrp_supply.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplyId;

    /** 物料ID（冗余，便于按物料汇总查询） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 分配数量 */
    private BigDecimal qty;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getPlanRunId() { return planRunId; }
    public void setPlanRunId(Long planRunId) { this.planRunId = planRunId; }

    public Long getRequirementId() { return requirementId; }
    public void setRequirementId(Long requirementId) { this.requirementId = requirementId; }

    public Long getSupplyId() { return supplyId; }
    public void setSupplyId(Long supplyId) { this.supplyId = supplyId; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }
}
