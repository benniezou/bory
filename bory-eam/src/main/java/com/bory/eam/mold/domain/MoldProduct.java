package com.bory.eam.mold.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 模具适用产品关系（design §4.2.2）
 * <p>
 * 物理删除（design §4.1）：唯一键 uk_mold_material_bom(mold_id, material_id, bom_key)
 * 直接成立，bom_key 为库侧生成列（ifnull(bom_id,0)），实体不映射。
 * 同一模具最多一个 is_default=1 的启用行，由 Service 保证。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@TableName("mold_product")
public class MoldProduct extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 模具ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moldId;

    /** 物料ID（逻辑关联 material，bory-plm） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** BOM ID（逻辑关联 material_bom，可空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bomId;

    /** 该产品使用穴数 */
    private Integer cavityCount;

    /** 标准循环时间(秒) */
    private BigDecimal standardCycleTime;

    /** 标准单次循环产量 */
    private BigDecimal standardOutput;

    /** 是否默认适用模具：1是/0否 */
    private Integer isDefault;

    /** 生效日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveDate;

    /** 失效日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expiryDate;

    /** 是否启用：1是/0否 */
    private Integer enabled;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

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
}
