package com.bory.qms.noncon.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 不合格品报告/NCR，对应数据库表 qm_nonconformance
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_nonconformance")
public class Nonconformance implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 不合格单号 */
    private String ncrNo;

    /** 来源：IQC/FAI/IPQC/OPQC/FQC/OQC/CUSTOMER/MANUAL */
    private String sourceType;

    /** 来源检验任务ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceTaskId;

    /** 来源检验执行单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceOrderId;

    /** 公司ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 场所/工厂ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long siteId;

    /** 物料/产品ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCodeSnapshot;

    /** 物料名称快照 */
    private String materialNameSnapshot;

    /** 供应商ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    /** 生产工单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productionOrderId;

    /** 不合格批次号 */
    private String batchNo;

    /** 受影响数量 */
    private BigDecimal affectedQty;

    /** 不合格数量 */
    private BigDecimal defectQty;

    /** 最高缺陷等级 */
    private String defectLevel;

    /** 不合格描述 */
    private String defectDescription;

    /** 初步原因分类 */
    private String rootCauseCategory;

    /** 责任方：SUPPLIER/PRODUCTION/ENGINEERING/WAREHOUSE/OTHER */
    private String responsibleType;

    /** 责任部门/责任对象ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long responsibleId;

    /** 是否需要冻结；V1.0质量异常默认1 */
    private Integer holdRequired;

    /** 状态：OPEN/REVIEWING/PROCESSING/VERIFYING/CLOSED/CANCELLED */
    private String ncrStatus;

    /** 报告人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reportedBy;

    /** 报告时间 */
    private Date reportedAt;

    /** 关闭人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long closedBy;

    /** 关闭时间 */
    private Date closedAt;

    /** 创建时间 */
    private Date createdAt;

    /** 更新时间 */
    private Date updatedAt;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getNcrNo()
    {
        return ncrNo;
    }

    public void setNcrNo(String ncrNo)
    {
        this.ncrNo = ncrNo;
    }

    public String getSourceType()
    {
        return sourceType;
    }

    public void setSourceType(String sourceType)
    {
        this.sourceType = sourceType;
    }

    public Long getSourceTaskId()
    {
        return sourceTaskId;
    }

    public void setSourceTaskId(Long sourceTaskId)
    {
        this.sourceTaskId = sourceTaskId;
    }

    public Long getSourceOrderId()
    {
        return sourceOrderId;
    }

    public void setSourceOrderId(Long sourceOrderId)
    {
        this.sourceOrderId = sourceOrderId;
    }

    public Long getCompanyId()
    {
        return companyId;
    }

    public void setCompanyId(Long companyId)
    {
        this.companyId = companyId;
    }

    public Long getSiteId()
    {
        return siteId;
    }

    public void setSiteId(Long siteId)
    {
        this.siteId = siteId;
    }

    public Long getMaterialId()
    {
        return materialId;
    }

    public void setMaterialId(Long materialId)
    {
        this.materialId = materialId;
    }

    public String getMaterialCodeSnapshot()
    {
        return materialCodeSnapshot;
    }

    public void setMaterialCodeSnapshot(String materialCodeSnapshot)
    {
        this.materialCodeSnapshot = materialCodeSnapshot;
    }

    public String getMaterialNameSnapshot()
    {
        return materialNameSnapshot;
    }

    public void setMaterialNameSnapshot(String materialNameSnapshot)
    {
        this.materialNameSnapshot = materialNameSnapshot;
    }

    public Long getSupplierId()
    {
        return supplierId;
    }

    public void setSupplierId(Long supplierId)
    {
        this.supplierId = supplierId;
    }

    public Long getProductionOrderId()
    {
        return productionOrderId;
    }

    public void setProductionOrderId(Long productionOrderId)
    {
        this.productionOrderId = productionOrderId;
    }

    public String getBatchNo()
    {
        return batchNo;
    }

    public void setBatchNo(String batchNo)
    {
        this.batchNo = batchNo;
    }

    public BigDecimal getAffectedQty()
    {
        return affectedQty;
    }

    public void setAffectedQty(BigDecimal affectedQty)
    {
        this.affectedQty = affectedQty;
    }

    public BigDecimal getDefectQty()
    {
        return defectQty;
    }

    public void setDefectQty(BigDecimal defectQty)
    {
        this.defectQty = defectQty;
    }

    public String getDefectLevel()
    {
        return defectLevel;
    }

    public void setDefectLevel(String defectLevel)
    {
        this.defectLevel = defectLevel;
    }

    public String getDefectDescription()
    {
        return defectDescription;
    }

    public void setDefectDescription(String defectDescription)
    {
        this.defectDescription = defectDescription;
    }

    public String getRootCauseCategory()
    {
        return rootCauseCategory;
    }

    public void setRootCauseCategory(String rootCauseCategory)
    {
        this.rootCauseCategory = rootCauseCategory;
    }

    public String getResponsibleType()
    {
        return responsibleType;
    }

    public void setResponsibleType(String responsibleType)
    {
        this.responsibleType = responsibleType;
    }

    public Long getResponsibleId()
    {
        return responsibleId;
    }

    public void setResponsibleId(Long responsibleId)
    {
        this.responsibleId = responsibleId;
    }

    public Integer getHoldRequired()
    {
        return holdRequired;
    }

    public void setHoldRequired(Integer holdRequired)
    {
        this.holdRequired = holdRequired;
    }

    public String getNcrStatus()
    {
        return ncrStatus;
    }

    public void setNcrStatus(String ncrStatus)
    {
        this.ncrStatus = ncrStatus;
    }

    public Long getReportedBy()
    {
        return reportedBy;
    }

    public void setReportedBy(Long reportedBy)
    {
        this.reportedBy = reportedBy;
    }

    public Date getReportedAt()
    {
        return reportedAt;
    }

    public void setReportedAt(Date reportedAt)
    {
        this.reportedAt = reportedAt;
    }

    public Long getClosedBy()
    {
        return closedBy;
    }

    public void setClosedBy(Long closedBy)
    {
        this.closedBy = closedBy;
    }

    public Date getClosedAt()
    {
        return closedAt;
    }

    public void setClosedAt(Date closedAt)
    {
        this.closedAt = closedAt;
    }

    public Date getCreatedAt()
    {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt)
    {
        this.createdAt = createdAt;
    }

    public Date getUpdatedAt()
    {
        return updatedAt;
    }

    public void setUpdatedAt(Date updatedAt)
    {
        this.updatedAt = updatedAt;
    }
}
