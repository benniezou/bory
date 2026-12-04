package com.bory.qc.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 检验标准基线，对应数据库表 quality_baseline
 * <p>
 * 按「供应商 > 物料 > 分类 > 通用」优先级匹配，命中启用中的基线才触发来料检验。
 * 同一编码 + 版本唯一（uk_baseline_code_ver），版本升级新增行而非覆盖。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("quality_baseline")
public class QcBaseline extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 检验标准编码 */
    private String baselineCode;

    /** 检验标准名称 */
    private String baselineName;

    /** 检验类型：IQC/IPQC/FQC/OQC/RQC */
    private String inspType;

    /** 适用物料ID（空=不限） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 适用物料编码快照 */
    private String materialCode;

    /** 适用物料分类ID（空=不限） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long categoryId;

    /** 特定供应商ID（空=不限） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    /** 版本号 */
    private String version;

    /** 抽样方案：FULL/GB2828_NORMAL/GB2828_TIGHT/GB2828_RELAXED/FIXED */
    private String samplingPlan;

    /** 主要缺陷 AQL */
    private BigDecimal aqlMajor;

    /** 次要缺陷 AQL */
    private BigDecimal aqlMinor;

    /** 状态：0正常 1停用 2草稿 */
    private String status;

    /** 生效日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveDate;

    /** 失效日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expiryDate;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 检验项目明细（非表字段，详情返回时装配） */
    @TableField(exist = false)
    private List<QcItem> items;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getBaselineCode() { return baselineCode; }
    public void setBaselineCode(String baselineCode) { this.baselineCode = baselineCode; }

    public String getBaselineName() { return baselineName; }
    public void setBaselineName(String baselineName) { this.baselineName = baselineName; }

    public String getInspType() { return inspType; }
    public void setInspType(String inspType) { this.inspType = inspType; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }

    public String getSamplingPlan() { return samplingPlan; }
    public void setSamplingPlan(String samplingPlan) { this.samplingPlan = samplingPlan; }

    public BigDecimal getAqlMajor() { return aqlMajor; }
    public void setAqlMajor(BigDecimal aqlMajor) { this.aqlMajor = aqlMajor; }

    public BigDecimal getAqlMinor() { return aqlMinor; }
    public void setAqlMinor(BigDecimal aqlMinor) { this.aqlMinor = aqlMinor; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }

    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public List<QcItem> getItems() { return items; }
    public void setItems(List<QcItem> items) { this.items = items; }
}
