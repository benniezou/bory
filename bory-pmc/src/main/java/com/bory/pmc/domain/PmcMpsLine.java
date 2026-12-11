package com.bory.pmc.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 主生产计划明细，对应数据库表 pmc_mps_line
 * <p>
 * grossDemandQty / supplyQty / netQty 是运算时点快照，用于审计「这个计划当时凭什么这么排」，
 * 不随库存变化实时刷新；要看实况走齐套模拟或 MRP 重算。
 * planQty 是计划员可调的量（默认 = 净需求），排程只消费 planQty。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("pmc_mps_line")
public class PmcMpsLine extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @NotNull(message = "MPS 明细行ID不能为空")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** MPS计划ID（pmc_mps_plan.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planId;

    /** 行号（10步进） */
    private Integer lineNo;

    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 规格型号快照 */
    private String specModel;

    /** 基本计量单位ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 计划期间开始 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate periodStart;

    /** 计划期间结束 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate periodEnd;

    /** 毛需求（运算时点该期间需求合计） */
    private BigDecimal grossDemandQty;

    /** 可用供应（库存可用 + 在途采购 + 委外在途 + 全部未结案工单剩余产出 + 已占MPS量） */
    private BigDecimal supplyQty;

    /** 净需求 = max(毛需求 − 可用供应, 0) */
    private BigDecimal netQty;

    /** 计划生产数量（默认=净需求，允许计划员调整） */
    @DecimalMin(value = "0", message = "计划生产数量不能为负数")
    private BigDecimal planQty;

    /** 期间内最早需求交期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate requiredDate;

    /** 行状态：字典 erp_pmc_mps_line_status（DRAFT/APPROVED/SCHEDULED/ORDERED/CLOSED） */
    private String lineStatus;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public Long getBaseUnitId() { return baseUnitId; }
    public void setBaseUnitId(Long baseUnitId) { this.baseUnitId = baseUnitId; }

    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }

    public LocalDate getPeriodStart() { return periodStart; }
    public void setPeriodStart(LocalDate periodStart) { this.periodStart = periodStart; }

    public LocalDate getPeriodEnd() { return periodEnd; }
    public void setPeriodEnd(LocalDate periodEnd) { this.periodEnd = periodEnd; }

    public BigDecimal getGrossDemandQty() { return grossDemandQty; }
    public void setGrossDemandQty(BigDecimal grossDemandQty) { this.grossDemandQty = grossDemandQty; }

    public BigDecimal getSupplyQty() { return supplyQty; }
    public void setSupplyQty(BigDecimal supplyQty) { this.supplyQty = supplyQty; }

    public BigDecimal getNetQty() { return netQty; }
    public void setNetQty(BigDecimal netQty) { this.netQty = netQty; }

    public BigDecimal getPlanQty() { return planQty; }
    public void setPlanQty(BigDecimal planQty) { this.planQty = planQty; }

    public LocalDate getRequiredDate() { return requiredDate; }
    public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }

    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
