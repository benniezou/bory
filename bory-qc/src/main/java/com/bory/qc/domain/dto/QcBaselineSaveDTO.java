package com.bory.qc.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.bory.qc.domain.QcItem;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 检验标准保存入参：主档字段 + 项目明细整单提交
 * <p>
 * id 为空走新建，非空走修改；项目明细不做增量更新，保存时按 baseline_id 整单替换。
 * 基线编码由人工维护（不走编码中心），同一编码 + 版本唯一。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class QcBaselineSaveDTO
{
    /** 主键ID（空=新建，非空=修改） */
    private Long id;

    /** 检验标准编码 */
    private String baselineCode;

    /** 检验标准名称 */
    private String baselineName;

    /** 检验类型：IQC/IPQC/FQC/OQC/RQC */
    private String inspType;

    /** 适用物料ID（空=不限） */
    private Long materialId;

    /** 适用物料分类ID（空=不限） */
    private Long categoryId;

    /** 特定供应商ID（空=不限） */
    private Long supplierId;

    /** 版本号，默认 V1.0 */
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

    /** 备注 */
    private String remark;

    /** 检验项目明细 */
    private List<QcItem> items = new ArrayList<>();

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

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public List<QcItem> getItems() { return items; }
    public void setItems(List<QcItem> items) { this.items = items; }
}
