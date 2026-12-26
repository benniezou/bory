package com.bory.fms.asset.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 资产分类默认折旧规则保存入参
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetCategoryDepreciationSaveDTO
{
    /** 资产分类ID（必须为末级分类） */
    @NotNull(message = "资产分类不能为空")
    private Long categoryId;

    /** 是否启用默认折旧参数：1是，0否 */
    private Integer enabled;

    /** 折旧方法：第一版仅 STRAIGHT_LINE */
    @NotBlank(message = "折旧方法不能为空")
    @Size(max = 30, message = "折旧方法长度不能超过30个字符")
    private String depreciationMethod;

    /** 预计使用年限（月） */
    @NotNull(message = "预计使用年限不能为空")
    @Min(value = 1, message = "预计使用年限必须大于0")
    private Integer usefulLifeMonths;

    /** 预计净残值率（%） */
    @NotNull(message = "预计净残值率不能为空")
    @DecimalMin(value = "0.00", message = "预计净残值率不能小于0")
    @DecimalMax(value = "100.00", message = "预计净残值率不能大于100")
    private BigDecimal residualRate;

    /** 折旧起算规则：NEXT_MONTH/CURRENT_MONTH/MANUAL */
    @NotBlank(message = "折旧起算规则不能为空")
    @Size(max = 30, message = "折旧起算规则长度不能超过30个字符")
    private String depreciationStartRule;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过500个字符")
    private String remark;

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public Integer getEnabled() { return enabled; }
    public void setEnabled(Integer enabled) { this.enabled = enabled; }

    public String getDepreciationMethod() { return depreciationMethod; }
    public void setDepreciationMethod(String depreciationMethod) { this.depreciationMethod = depreciationMethod; }

    public Integer getUsefulLifeMonths() { return usefulLifeMonths; }
    public void setUsefulLifeMonths(Integer usefulLifeMonths) { this.usefulLifeMonths = usefulLifeMonths; }

    public BigDecimal getResidualRate() { return residualRate; }
    public void setResidualRate(BigDecimal residualRate) { this.residualRate = residualRate; }

    public String getDepreciationStartRule() { return depreciationStartRule; }
    public void setDepreciationStartRule(String depreciationStartRule) { this.depreciationStartRule = depreciationStartRule; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
