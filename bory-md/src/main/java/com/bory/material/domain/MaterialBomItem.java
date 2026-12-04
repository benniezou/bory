package com.bory.material.domain;

import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * BOM 子件明细实体，对应数据库表 material_bom_item
 * <p>
 * 同一 BOM 下 line_no 唯一（库端 uk_bom_line_no 兜底）。用量用「分子/分母」表达配比，
 * 实际单层用量 = 分子 / 分母 / 成品基准数量 × (1 + 损耗率/100)，由引擎服务统一计算。
 * 表无 del_flag 列，删除是物理删除（随 BOM 草稿整行替换）。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("material_bom_item")
public class MaterialBomItem extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属BOM主表ID，关联 material_bom.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bomId;

    /** 行号，建议 10 递增 */
    @Min(value = 1, message = "行号必须大于0")
    private Integer lineNo;

    /** 子件物料ID，关联 material.id */
    @NotNull(message = "子件物料ID不能为空")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long childMaterialId;

    /** 发料计量单位ID */
    @NotNull(message = "发料计量单位ID不能为空")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long unitId;

    /** 用量分子（基础用量） */
    @DecimalMin(value = "0.000001", message = "用量分子必须大于0")
    private BigDecimal numeratorQty;

    /** 用量分母（支持比例配比，如 1/100） */
    @DecimalMin(value = "0.000001", message = "用量分母必须大于0")
    private BigDecimal denominatorQty;

    /** 工艺损耗率（%），如 2.5 代表 2.5% */
    @DecimalMin(value = "0", message = "损耗率不能为负数")
    private BigDecimal scrapRate;

    /** 装配工序号，如 OP10、OP20 */
    @Size(max = 32, message = "工序号长度不能超过32个字符")
    private String operationSeq;

    /** 装配位号，如 R1,R2,C5 */
    @Size(max = 255, message = "位号长度不能超过255个字符")
    private String positionNo;

    /** 供应方式：取字典 erp_bom_supply_type（1正常领料 2倒冲扣料 3虚拟件展开 4客供料） */
    @Pattern(regexp = "[1234]", message = "供应方式只能是1（正常领料）、2（倒冲扣料）、3（虚拟件展开）或4（客供料）")
    private String supplyType;

    /** 替代料列表，非数据库字段，详情查询时填充 */
    @TableField(exist = false)
    private List<MaterialBomSubstitute> substitutes;

    /** 子件物料编码，非数据库字段，详情查询时填充 */
    @TableField(exist = false)
    private String childMaterialCode;

    /** 子件物料名称，非数据库字段，详情查询时填充 */
    @TableField(exist = false)
    private String childMaterialName;

    /** 子件规格型号，非数据库字段，详情查询时填充 */
    @TableField(exist = false)
    private String childSpecModel;

    /** 发料单位名称，非数据库字段，详情查询时填充 */
    @TableField(exist = false)
    private String childUnitName;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getChildMaterialId() { return childMaterialId; }
    public void setChildMaterialId(Long childMaterialId) { this.childMaterialId = childMaterialId; }

    public Long getUnitId() { return unitId; }
    public void setUnitId(Long unitId) { this.unitId = unitId; }

    public BigDecimal getNumeratorQty() { return numeratorQty; }
    public void setNumeratorQty(BigDecimal numeratorQty) { this.numeratorQty = numeratorQty; }

    public BigDecimal getDenominatorQty() { return denominatorQty; }
    public void setDenominatorQty(BigDecimal denominatorQty) { this.denominatorQty = denominatorQty; }

    public BigDecimal getScrapRate() { return scrapRate; }
    public void setScrapRate(BigDecimal scrapRate) { this.scrapRate = scrapRate; }

    public String getOperationSeq() { return operationSeq; }
    public void setOperationSeq(String operationSeq) { this.operationSeq = operationSeq; }

    public String getPositionNo() { return positionNo; }
    public void setPositionNo(String positionNo) { this.positionNo = positionNo; }

    public String getSupplyType() { return supplyType; }
    public void setSupplyType(String supplyType) { this.supplyType = supplyType; }

    public List<MaterialBomSubstitute> getSubstitutes() { return substitutes; }
    public void setSubstitutes(List<MaterialBomSubstitute> substitutes) { this.substitutes = substitutes; }

    public String getChildMaterialCode() { return childMaterialCode; }
    public void setChildMaterialCode(String childMaterialCode) { this.childMaterialCode = childMaterialCode; }

    public String getChildMaterialName() { return childMaterialName; }
    public void setChildMaterialName(String childMaterialName) { this.childMaterialName = childMaterialName; }

    public String getChildSpecModel() { return childSpecModel; }
    public void setChildSpecModel(String childSpecModel) { this.childSpecModel = childSpecModel; }

    public String getChildUnitName() { return childUnitName; }
    public void setChildUnitName(String childUnitName) { this.childUnitName = childUnitName; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("bomId", getBomId())
                .append("lineNo", getLineNo())
                .append("childMaterialId", getChildMaterialId())
                .append("unitId", getUnitId())
                .append("numeratorQty", getNumeratorQty())
                .append("denominatorQty", getDenominatorQty())
                .append("scrapRate", getScrapRate())
                .append("operationSeq", getOperationSeq())
                .append("positionNo", getPositionNo())
                .append("supplyType", getSupplyType())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
