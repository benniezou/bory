package com.bory.qc.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 检验标准项目明细，对应数据库表 quality_item
 * <p>
 * 隶属于检验基线，定义标准值/上下限/检验方法与缺陷等级；
 * 建批时按基线快照展开为待检项目，判定时与实测结果合并展示。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("quality_item")
public class QcItem extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属检验标准ID（quality_baseline.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baselineId;

    /** 检验项目编码 */
    private String itemCode;

    /** 检验项目名称 */
    private String itemName;

    /** 项目分类：APPEARANCE/DIMENSION/FUNCTION/CHEMICAL/PACKAGING */
    private String itemCategory;

    /** 缺陷等级：CR/MAJOR/MINOR */
    private String defectLevel;

    /** 值类型：NUMERIC/BOOLEAN/TEXT */
    private String valueType;

    /** 标准值（定量有效） */
    private BigDecimal standardVal;

    /** 上限值 USL */
    private BigDecimal upperLimit;

    /** 下限值 LSL */
    private BigDecimal lowerLimit;

    /** 计量单位 */
    private String unit;

    /** 检测工具/仪器 */
    private String inspectionTool;

    /** 检测方法与判定标准描述 */
    private String inspectionMethod;

    /** 是否必检项：1是 0否 */
    private String isMandatory;

    /** 显示排序 */
    private Integer sortOrder;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getBaselineId() { return baselineId; }
    public void setBaselineId(Long baselineId) { this.baselineId = baselineId; }

    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }

    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }

    public String getItemCategory() { return itemCategory; }
    public void setItemCategory(String itemCategory) { this.itemCategory = itemCategory; }

    public String getDefectLevel() { return defectLevel; }
    public void setDefectLevel(String defectLevel) { this.defectLevel = defectLevel; }

    public String getValueType() { return valueType; }
    public void setValueType(String valueType) { this.valueType = valueType; }

    public BigDecimal getStandardVal() { return standardVal; }
    public void setStandardVal(BigDecimal standardVal) { this.standardVal = standardVal; }

    public BigDecimal getUpperLimit() { return upperLimit; }
    public void setUpperLimit(BigDecimal upperLimit) { this.upperLimit = upperLimit; }

    public BigDecimal getLowerLimit() { return lowerLimit; }
    public void setLowerLimit(BigDecimal lowerLimit) { this.lowerLimit = lowerLimit; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public String getInspectionTool() { return inspectionTool; }
    public void setInspectionTool(String inspectionTool) { this.inspectionTool = inspectionTool; }

    public String getInspectionMethod() { return inspectionMethod; }
    public void setInspectionMethod(String inspectionMethod) { this.inspectionMethod = inspectionMethod; }

    public String getIsMandatory() { return isMandatory; }
    public void setIsMandatory(String isMandatory) { this.isMandatory = isMandatory; }

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
