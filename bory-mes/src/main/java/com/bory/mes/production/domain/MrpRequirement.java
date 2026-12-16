package com.bory.mes.production.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * MRP 需求快照，对应数据库表 mrp_requirement
 * <p>
 * 每次运算按 plan_run_id 整批重建：顶层行来自未结案工单用料明细，
 * 制造件按默认已发布 BOM 逐层展开为子需求行，parent_id 串成树。
 * supply_type 描述需求属性（BUY/MAKE/PHANTOM/CUSTOMER_SUPPLIED），
 * bom_state 描述展开结果（LEAF/EXPANDED/BUY_FALLBACK/CYCLE_CUT/DEPTH_CUT）；
 * 环与超深度截断都回退为采购叶子，保证缺料可见。
 * 快照表不建 del_flag，按批次物理删除重建。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("mrp_requirement")
public class MrpRequirement extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 运算批次ID（mrp_plan_run.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planRunId;

    /** 上层需求行ID（顶层为空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    /** 来源工单ID（顶层行必填） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long rootMoId;

    /** 来源工单号 */
    private String rootMoNo;

    /** 展开层级（顶层=0） */
    private Integer materialLevel;

    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 基本单位ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 需求属性：BUY / MAKE / PHANTOM / CUSTOMER_SUPPLIED */
    private String supplyType;

    /** 展开状态：LEAF / EXPANDED / BUY_FALLBACK / CYCLE_CUT / DEPTH_CUT / CUSTOMER_SUPPLIED */
    private String bomState;

    /** 命中的默认已发布BOM ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bomId;

    /** 毛需求 */
    private BigDecimal grossQty;

    /** 已分配供应量 */
    private BigDecimal allocatedQty;

    /** 净需求 = max(毛需求 − 已分配, 0) */
    private BigDecimal netQty;

    /** 需求日期（顶层取最早计划完工日，子件继承父行） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate requiredDate;

    /** 物料ID路径（从顶层到本行，逗号分隔，用于防环） */
    private String path;

    /**
     * 父需求行对应的生产建议ID（瞬态，引擎展开时回填）：
     * MAKE 件产出生产建议后，由子需求行携带父建议ID串父子链路，
     * 快照落库时映射为 mrp_production_suggestion.parent_suggestion_id。
     */
    @TableField(exist = false)
    private Long parentProductionSuggestionId;

    /** 本行展开为制造件时生成的生产建议ID（瞬态，供子件行回填父建议ID） */
    @TableField(exist = false)
    private Long productionSuggestionId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getPlanRunId() { return planRunId; }
    public void setPlanRunId(Long planRunId) { this.planRunId = planRunId; }

    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }

    public Long getRootMoId() { return rootMoId; }
    public void setRootMoId(Long rootMoId) { this.rootMoId = rootMoId; }

    public String getRootMoNo() { return rootMoNo; }
    public void setRootMoNo(String rootMoNo) { this.rootMoNo = rootMoNo; }

    public Integer getMaterialLevel() { return materialLevel; }
    public void setMaterialLevel(Integer materialLevel) { this.materialLevel = materialLevel; }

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

    public String getSupplyType() { return supplyType; }
    public void setSupplyType(String supplyType) { this.supplyType = supplyType; }

    public String getBomState() { return bomState; }
    public void setBomState(String bomState) { this.bomState = bomState; }

    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }

    public BigDecimal getGrossQty() { return grossQty; }
    public void setGrossQty(BigDecimal grossQty) { this.grossQty = grossQty; }

    public BigDecimal getAllocatedQty() { return allocatedQty; }
    public void setAllocatedQty(BigDecimal allocatedQty) { this.allocatedQty = allocatedQty; }

    public BigDecimal getNetQty() { return netQty; }
    public void setNetQty(BigDecimal netQty) { this.netQty = netQty; }

    public LocalDate getRequiredDate() { return requiredDate; }
    public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }

    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }

    public Long getParentProductionSuggestionId() { return parentProductionSuggestionId; }
    public void setParentProductionSuggestionId(Long parentProductionSuggestionId) { this.parentProductionSuggestionId = parentProductionSuggestionId; }

    public Long getProductionSuggestionId() { return productionSuggestionId; }
    public void setProductionSuggestionId(Long productionSuggestionId) { this.productionSuggestionId = productionSuggestionId; }
}
