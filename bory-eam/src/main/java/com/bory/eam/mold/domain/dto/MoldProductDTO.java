package com.bory.eam.mold.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 适用产品新增/编辑入参（design §4.2.2）
 * <p>
 * 物料/BOM 的存在性与归属、默认项唯一、日期区间、重复组合均由
 * IMoldProductService 校验；此 DTO 只做基础形状约束。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public class MoldProductDTO
{
    /** 物料ID（bory-plm） */
    @NotNull(message = "适用物料不能为空")
    private Long materialId;

    /** BOM ID（可空：不绑定具体版本） */
    private Long bomId;

    /** 该产品使用穴数 */
    @Min(value = 1, message = "穴数必须大于0")
    private Integer cavityCount;

    /** 标准循环时间(秒) */
    @DecimalMin(value = "0", message = "标准循环时间不能为负")
    private BigDecimal standardCycleTime;

    /** 标准单次循环产量 */
    @DecimalMin(value = "0", message = "标准产量不能为负")
    private BigDecimal standardOutput;

    /** 是否默认：1是/0否 */
    private Integer isDefault;

    /** 生效日期 */
    private LocalDate effectiveDate;

    /** 失效日期 */
    private LocalDate expiryDate;

    /** 是否启用：1是/0否 */
    private Integer enabled;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过500")
    private String remark;

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }

    public Integer getCavityCount() { return cavityCount; }
    public void setCavityCount(Integer cavityCount) { this.cavityCount = cavityCount; }

    public BigDecimal getStandardCycleTime() { return standardCycleTime; }
    public void setStandardCycleTime(BigDecimal standardCycleTime) { this.standardCycleTime = standardCycleTime; }

    public BigDecimal getStandardOutput() { return standardOutput; }
    public void setStandardOutput(BigDecimal standardOutput) { this.standardOutput = standardOutput; }

    public Integer getIsDefault() { return isDefault; }
    public void setIsDefault(Integer isDefault) { this.isDefault = isDefault; }

    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }

    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }

    public Integer getEnabled() { return enabled; }
    public void setEnabled(Integer enabled) { this.enabled = enabled; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
