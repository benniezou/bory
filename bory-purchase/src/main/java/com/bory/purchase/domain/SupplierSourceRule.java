package com.bory.purchase.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 供应商分配策略，对应数据库表 supplier_source_rule
 * <p>
 * 同一物料可配一组或多组供应商：FIXED_RATE 模式下组内 allocation_rate 合计必须等于 100%，
 * PRIORITY 模式按 priority 从小到大顺位下单，MANUAL 模式只做参考不自动分配。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("supplier_source_rule")
public class SupplierSourceRule extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 物料ID（material.id） */
    @NotNull(message = "物料不能为空")
    private Long materialId;

    /** 供货关系ID（supplier_capability.id） */
    @NotNull(message = "供应商供货关系不能为空")
    private Long supplierMaterialId;

    /** 分配策略组：同组共享比例规则，默认 DEFAULT */
    private String allocationGroup;

    /** 采购优先级（数字越小越优先） */
    private Integer priority;

    /** 分配比例（%），60.0000 表示 60% */
    private BigDecimal allocationRate;

    /** 分配模式：字典 erp_allocation_mode（FIXED_RATE/PRIORITY/MANUAL） */
    private String allocationMode;

    /** 生效日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    @NotNull(message = "生效日期不能为空")
    private LocalDate effectiveDate;

    /** 结束日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    @NotNull(message = "结束日期不能为空")
    private LocalDate expiryDate;

    /** 策略状态：ACTIVE生效 / INACTIVE停用 / EXPIRED过期 */
    private String status;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 供应商ID，查询时回填 */
    @TableField(exist = false)
    private Long supplierId;

    /** 供应商名称，查询时回填 */
    @TableField(exist = false)
    private String supplierName;

    /** 物料编码，查询时回填 */
    @TableField(exist = false)
    private String materialCode;

    /** 物料名称，查询时回填 */
    @TableField(exist = false)
    private String materialName;

    /** 供货资格状态，查询时回填 */
    @TableField(exist = false)
    private String qualificationStatus;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public Long getSupplierMaterialId() { return supplierMaterialId; }
    public void setSupplierMaterialId(Long supplierMaterialId) { this.supplierMaterialId = supplierMaterialId; }

    public String getAllocationGroup() { return allocationGroup; }
    public void setAllocationGroup(String allocationGroup) { this.allocationGroup = allocationGroup; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public BigDecimal getAllocationRate() { return allocationRate; }
    public void setAllocationRate(BigDecimal allocationRate) { this.allocationRate = allocationRate; }

    public String getAllocationMode() { return allocationMode; }
    public void setAllocationMode(String allocationMode) { this.allocationMode = allocationMode; }

    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }

    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getQualificationStatus() { return qualificationStatus; }
    public void setQualificationStatus(String qualificationStatus) { this.qualificationStatus = qualificationStatus; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("materialId", getMaterialId())
                .append("supplierMaterialId", getSupplierMaterialId())
                .append("allocationGroup", getAllocationGroup())
                .append("priority", getPriority())
                .append("allocationRate", getAllocationRate())
                .append("allocationMode", getAllocationMode())
                .append("status", getStatus())
                .toString();
    }
}
