package com.bory.gad.asset.domain.vo;

import java.math.BigDecimal;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 资产分类默认折旧规则视图
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetCategoryDepreciationVO
{
    /** 资产分类ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long categoryId;

    /** 折旧方法 */
    private String depreciationMethod;

    /** 预计使用年限（月） */
    private Integer usefulLifeMonths;

    /** 预计净残值率（%） */
    private BigDecimal residualRate;

    /** 年折旧率，小数形式（0.095 表示 9.5%） */
    private BigDecimal annualDepreciationRate;

    /** 折旧起算规则 */
    private String depreciationStartRule;

    /** 是否启用默认折旧参数 */
    private Integer enabled;

    /** 是否已配置完整默认参数（enabled=1 且方法与年限非空） */
    private Boolean configured;

    /** 备注 */
    private String remark;

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public String getDepreciationMethod() { return depreciationMethod; }
    public void setDepreciationMethod(String depreciationMethod) { this.depreciationMethod = depreciationMethod; }

    public Integer getUsefulLifeMonths() { return usefulLifeMonths; }
    public void setUsefulLifeMonths(Integer usefulLifeMonths) { this.usefulLifeMonths = usefulLifeMonths; }

    public BigDecimal getResidualRate() { return residualRate; }
    public void setResidualRate(BigDecimal residualRate) { this.residualRate = residualRate; }

    public BigDecimal getAnnualDepreciationRate() { return annualDepreciationRate; }
    public void setAnnualDepreciationRate(BigDecimal annualDepreciationRate) { this.annualDepreciationRate = annualDepreciationRate; }

    public String getDepreciationStartRule() { return depreciationStartRule; }
    public void setDepreciationStartRule(String depreciationStartRule) { this.depreciationStartRule = depreciationStartRule; }

    public Integer getEnabled() { return enabled; }
    public void setEnabled(Integer enabled) { this.enabled = enabled; }

    public Boolean getConfigured() { return configured; }
    public void setConfigured(Boolean configured) { this.configured = configured; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
