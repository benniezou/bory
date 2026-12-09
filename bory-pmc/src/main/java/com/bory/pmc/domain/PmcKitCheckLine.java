package com.bory.pmc.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 齐套检查明细，对应表 pmc_kit_check_line
 * <p>
 * 只落 allocatedQty / shortageQty 汇总口径。供应构成（库存/在途/委外各占多少）
 * 由明细接口按当前时点重算返回，不落列，避免检查单与库存实况漂移。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("pmc_kit_check_line")
public class PmcKitCheckLine extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 齐套检查单ID（pmc_kit_check.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long checkId;

    /** 行号（10步进） */
    private Integer lineNo;

    /** 生产工单ID（production_order.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productionOrderId;

    /** 生产工单号快照 */
    private String productionOrderNo;

    /** 工单用料行ID（production_order_material.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moMaterialId;

    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 基本计量单位ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 待领需求量（required − issued + returned，与 MRP 口径一致） */
    private BigDecimal requiredQty;

    /** 本次模拟分配到的供应量 */
    private BigDecimal allocatedQty;

    /** 缺口 = max(待领需求 − 模拟分配, 0) */
    private BigDecimal shortageQty;

    /** 需求日期（取工单计划完工日） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate requiredDate;

    /** 行状态：字典 erp_pmc_kit_line_status（KITTING可齐套/SHORTAGE缺料） */
    private String lineStatus;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCheckId() { return checkId; }
    public void setCheckId(Long checkId) { this.checkId = checkId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getProductionOrderId() { return productionOrderId; }
    public void setProductionOrderId(Long productionOrderId) { this.productionOrderId = productionOrderId; }

    public String getProductionOrderNo() { return productionOrderNo; }
    public void setProductionOrderNo(String productionOrderNo) { this.productionOrderNo = productionOrderNo; }

    public Long getMoMaterialId() { return moMaterialId; }
    public void setMoMaterialId(Long moMaterialId) { this.moMaterialId = moMaterialId; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public Long getBaseUnitId() { return baseUnitId; }
    public void setBaseUnitId(Long baseUnitId) { this.baseUnitId = baseUnitId; }

    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }

    public BigDecimal getRequiredQty() { return requiredQty; }
    public void setRequiredQty(BigDecimal requiredQty) { this.requiredQty = requiredQty; }

    public BigDecimal getAllocatedQty() { return allocatedQty; }
    public void setAllocatedQty(BigDecimal allocatedQty) { this.allocatedQty = allocatedQty; }

    public BigDecimal getShortageQty() { return shortageQty; }
    public void setShortageQty(BigDecimal shortageQty) { this.shortageQty = shortageQty; }

    public LocalDate getRequiredDate() { return requiredDate; }
    public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }

    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
