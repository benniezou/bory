package com.bory.material.domain.vo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * 多级 BOM 树节点视图
 * <p>
 * unitUsagePerParent 是「单层用量（含损耗）」，totalGrossQty 是乘以父级毛需求后的累计值；
 * hasSubBom 标记该子件自身是否还有已发布 BOM，可继续下钻。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public class MaterialBomTreeNodeVO
{
    /** 层级，根节点为 0 */
    private Integer level;

    /** 所在 BOM 主表ID */
    private Long bomId;

    /** 子件行ID */
    private Long bomItemId;

    /** 行号 */
    private Integer lineNo;

    /** 物料ID */
    private Long materialId;

    /** 物料编码 */
    private String materialCode;

    /** 物料名称 */
    private String materialName;

    /** 规格型号 */
    private String specModel;

    /** 发料计量单位ID */
    private Long unitId;

    /** 发料计量单位名称 */
    private String unitName;

    /** 供应方式 */
    private String supplyType;

    /** 工序号 */
    private String operationSeq;

    /** 位号 */
    private String positionNo;

    /** 单层用量（含损耗） */
    private BigDecimal unitUsagePerParent;

    /** 累计毛需求量 */
    private BigDecimal totalGrossQty;

    /** 是否还有下级 BOM */
    private boolean hasSubBom;

    /** 子节点 */
    private List<MaterialBomTreeNodeVO> children = new ArrayList<>();

    /**
     * 该子件行的替代组（BORY-12-0131 附加输出）：仅在存在有效期内且比例合法的替代料时填充，
     * 无替代料时为 null，不影响既有节点的层级、用量与汇总口径。
     */
    private List<MaterialBomSubstituteGroupVO> substituteGroups;

    public Integer getLevel() { return level; }
    public void setLevel(Integer level) { this.level = level; }

    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }

    public Long getBomItemId() { return bomItemId; }
    public void setBomItemId(Long bomItemId) { this.bomItemId = bomItemId; }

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

    public Long getUnitId() { return unitId; }
    public void setUnitId(Long unitId) { this.unitId = unitId; }

    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }

    public String getSupplyType() { return supplyType; }
    public void setSupplyType(String supplyType) { this.supplyType = supplyType; }

    public String getOperationSeq() { return operationSeq; }
    public void setOperationSeq(String operationSeq) { this.operationSeq = operationSeq; }

    public String getPositionNo() { return positionNo; }
    public void setPositionNo(String positionNo) { this.positionNo = positionNo; }

    public BigDecimal getUnitUsagePerParent() { return unitUsagePerParent; }
    public void setUnitUsagePerParent(BigDecimal unitUsagePerParent) { this.unitUsagePerParent = unitUsagePerParent; }

    public BigDecimal getTotalGrossQty() { return totalGrossQty; }
    public void setTotalGrossQty(BigDecimal totalGrossQty) { this.totalGrossQty = totalGrossQty; }

    public boolean isHasSubBom() { return hasSubBom; }
    public void setHasSubBom(boolean hasSubBom) { this.hasSubBom = hasSubBom; }

    public List<MaterialBomTreeNodeVO> getChildren() { return children; }
    public void setChildren(List<MaterialBomTreeNodeVO> children) { this.children = children; }

    public List<MaterialBomSubstituteGroupVO> getSubstituteGroups() { return substituteGroups; }
    public void setSubstituteGroups(List<MaterialBomSubstituteGroupVO> substituteGroups) { this.substituteGroups = substituteGroups; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("level", getLevel())
                .append("bomId", getBomId())
                .append("bomItemId", getBomItemId())
                .append("lineNo", getLineNo())
                .append("materialId", getMaterialId())
                .append("materialCode", getMaterialCode())
                .append("materialName", getMaterialName())
                .append("specModel", getSpecModel())
                .append("unitId", getUnitId())
                .append("unitName", getUnitName())
                .append("supplyType", getSupplyType())
                .append("operationSeq", getOperationSeq())
                .append("positionNo", getPositionNo())
                .append("unitUsagePerParent", getUnitUsagePerParent())
                .append("totalGrossQty", getTotalGrossQty())
                .append("hasSubBom", isHasSubBom())
                .append("substituteGroups", getSubstituteGroups())
                .append("children", getChildren())
                .toString();
    }
}
