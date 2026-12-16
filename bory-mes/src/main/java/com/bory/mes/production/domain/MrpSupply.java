package com.bory.mes.production.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * MRP 供应快照，对应数据库表 mrp_supply
 * <p>
 * 供应侧按「物料 + 来源类型」聚合为池：STOCK 即时可用库存、RESERVATION
 * 未结案工单有效预占、PO 在途采购（已生效未完成且在到货时间窗内）、
 * SUGGESTION 已占用建议（OPEN ∪ 已转且申请未删）。
 * 库存与预占 available_date 为空表示立即可用；PO 取最早到货日，建议取最早需求日。
 * 快照表不建 del_flag，按批次物理删除重建。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("mrp_supply")
public class MrpSupply extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 运算批次ID（mrp_plan_run.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planRunId;

    /** 供应类型：STOCK / RESERVATION / PO / SUGGESTION */
    private String supplyType;

    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 供应数量 */
    private BigDecimal qty;

    /** 可用日期（库存/预占为空=立即可用；PO取最早到货日；建议取最早需求日） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate availableDate;

    /** 来源摘要（PO单号范围/建议号范围等，分析用） */
    private String sourceNo;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getPlanRunId() { return planRunId; }
    public void setPlanRunId(Long planRunId) { this.planRunId = planRunId; }

    public String getSupplyType() { return supplyType; }
    public void setSupplyType(String supplyType) { this.supplyType = supplyType; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }

    public LocalDate getAvailableDate() { return availableDate; }
    public void setAvailableDate(LocalDate availableDate) { this.availableDate = availableDate; }

    public String getSourceNo() { return sourceNo; }
    public void setSourceNo(String sourceNo) { this.sourceNo = sourceNo; }
}
