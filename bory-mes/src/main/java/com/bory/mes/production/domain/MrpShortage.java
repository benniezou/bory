package com.bory.mes.production.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.ser.std.ToStringSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * MRP 缺口快照，对应数据库表 mrp_shortage
 * <p>
 * 每行 = 一条需求行的未满足部分（净需求）。只有采购叶子、无 BOM 的制造件、
 * BOM 环/超深度截断行才写入；已展开的制造件与客供料不写缺口。
 * 建议生成按物料聚合本表后一物料一条。快照表不建 del_flag，按批次物理删除重建。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("mrp_shortage")
public class MrpShortage extends BaseEntity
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

    /** 缺口数量 = 本行净需求 */
    private BigDecimal shortageQty;

    /** 需求日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate requiredDate;

    /** 缺口成因：LEAF / BUY_FALLBACK / CYCLE_CUT / DEPTH_CUT */
    private String bomState;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getPlanRunId() { return planRunId; }
    public void setPlanRunId(Long planRunId) { this.planRunId = planRunId; }

    public Long getRequirementId() { return requirementId; }
    public void setRequirementId(Long requirementId) { this.requirementId = requirementId; }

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

    public BigDecimal getShortageQty() { return shortageQty; }
    public void setShortageQty(BigDecimal shortageQty) { this.shortageQty = shortageQty; }

    public LocalDate getRequiredDate() { return requiredDate; }
    public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }

    public String getBomState() { return bomState; }
    public void setBomState(String bomState) { this.bomState = bomState; }
}
