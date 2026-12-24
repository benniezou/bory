package com.bory.material.domain.vo;

import java.math.BigDecimal;
import java.util.Date;

import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * 物料反查（where-used）行视图
 * <p>
 * 一行代表「某条 BOM 明细引用了目标物料」，同时带出成品物料的料号/品名/规格与
 * BOM 版本信息，前端无需再按 ID 回查即可展示，并可据此打开成品的结构分析。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public class MaterialBomWhereUsedVO
{
    /** BOM 主表ID */
    private Long bomId;

    /** BOM 单号 */
    private String bomNo;

    /** BOM类型：1制造BOM 2工程BOM 3成本BOM */
    private String bomType;

    /** 版本号 */
    private String bomVersion;

    /** BOM状态：0草稿 1审核中 2已发布 3已归档 */
    private String bomStatus;

    /** 是否默认生效版本：0否 1是 */
    private String isDefault;

    /** 发布生效时间 */
    private Date effectiveTime;

    /** 成品物料ID */
    private Long parentMaterialId;

    /** 成品料号 */
    private String parentMaterialCode;

    /** 成品名称 */
    private String parentMaterialName;

    /** 成品规格型号 */
    private String parentSpecModel;

    /** 子件行ID */
    private Long bomItemId;

    /** 行号 */
    private Integer lineNo;

    /** 用量分子 */
    private BigDecimal numeratorQty;

    /** 用量分母 */
    private BigDecimal denominatorQty;

    /** 工艺损耗率（%） */
    private BigDecimal scrapRate;

    /** 发料计量单位ID */
    private Long unitId;

    /** 发料计量单位名称 */
    private String unitName;

    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }

    public String getBomNo() { return bomNo; }
    public void setBomNo(String bomNo) { this.bomNo = bomNo; }

    public String getBomType() { return bomType; }
    public void setBomType(String bomType) { this.bomType = bomType; }

    public String getBomVersion() { return bomVersion; }
    public void setBomVersion(String bomVersion) { this.bomVersion = bomVersion; }

    public String getBomStatus() { return bomStatus; }
    public void setBomStatus(String bomStatus) { this.bomStatus = bomStatus; }

    public String getIsDefault() { return isDefault; }
    public void setIsDefault(String isDefault) { this.isDefault = isDefault; }

    public Date getEffectiveTime() { return effectiveTime; }
    public void setEffectiveTime(Date effectiveTime) { this.effectiveTime = effectiveTime; }

    public Long getParentMaterialId() { return parentMaterialId; }
    public void setParentMaterialId(Long parentMaterialId) { this.parentMaterialId = parentMaterialId; }

    public String getParentMaterialCode() { return parentMaterialCode; }
    public void setParentMaterialCode(String parentMaterialCode) { this.parentMaterialCode = parentMaterialCode; }

    public String getParentMaterialName() { return parentMaterialName; }
    public void setParentMaterialName(String parentMaterialName) { this.parentMaterialName = parentMaterialName; }

    public String getParentSpecModel() { return parentSpecModel; }
    public void setParentSpecModel(String parentSpecModel) { this.parentSpecModel = parentSpecModel; }

    public Long getBomItemId() { return bomItemId; }
    public void setBomItemId(Long bomItemId) { this.bomItemId = bomItemId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public BigDecimal getNumeratorQty() { return numeratorQty; }
    public void setNumeratorQty(BigDecimal numeratorQty) { this.numeratorQty = numeratorQty; }

    public BigDecimal getDenominatorQty() { return denominatorQty; }
    public void setDenominatorQty(BigDecimal denominatorQty) { this.denominatorQty = denominatorQty; }

    public BigDecimal getScrapRate() { return scrapRate; }
    public void setScrapRate(BigDecimal scrapRate) { this.scrapRate = scrapRate; }

    public Long getUnitId() { return unitId; }
    public void setUnitId(Long unitId) { this.unitId = unitId; }

    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("bomId", getBomId())
                .append("bomNo", getBomNo())
                .append("bomType", getBomType())
                .append("bomVersion", getBomVersion())
                .append("bomStatus", getBomStatus())
                .append("isDefault", getIsDefault())
                .append("effectiveTime", getEffectiveTime())
                .append("parentMaterialId", getParentMaterialId())
                .append("parentMaterialCode", getParentMaterialCode())
                .append("parentMaterialName", getParentMaterialName())
                .append("parentSpecModel", getParentSpecModel())
                .append("bomItemId", getBomItemId())
                .append("lineNo", getLineNo())
                .append("numeratorQty", getNumeratorQty())
                .append("denominatorQty", getDenominatorQty())
                .append("scrapRate", getScrapRate())
                .append("unitId", getUnitId())
                .append("unitName", getUnitName())
                .toString();
    }
}
