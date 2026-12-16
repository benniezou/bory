package com.bory.gad.asset.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 固定资产分类默认折旧规则，对应数据库表 asset_category_depreciation
 * <p>
 * 仅提供新建资产时的默认值；资产档案保存自己的实际参数快照，
 * 修改本表不回顾、不覆盖已建档资产。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
@TableName("asset_category_depreciation")
public class AssetCategoryDepreciation extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 资产分类ID（末级分类） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long categoryId;

    /** 折旧方法：STRAIGHT_LINE等 */
    private String depreciationMethod;

    /** 预计使用年限，单位月 */
    private Integer usefulLifeMonths;

    /** 预计净残值率，百分数形式（5% 保存为 5.0000） */
    private BigDecimal residualRate;

    /** 年折旧率，小数形式（0.095 表示 9.5%），=(1-净残值率)/最低折旧年限 */
    private BigDecimal annualDepreciationRate;

    /** 折旧起算规则：NEXT_MONTH/CURRENT_MONTH/MANUAL */
    private String depreciationStartRule;

    /** 是否启用默认折旧参数：1是，0否 */
    private Integer enabled;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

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
}
