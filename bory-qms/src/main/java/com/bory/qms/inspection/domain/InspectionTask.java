package com.bory.qms.inspection.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 质量检验任务，对应数据库表 qm_inspection_task
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_inspection_task")
public class InspectionTask implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 检验任务单号 */
    private String taskNo;

    /** 检验类型：IQC/FAI/IPQC/OPQC/FQC/OQC */
    private String inspectionType;

    /** 来源类型：PO_RECEIPT/MO/MO_OPERATION/SHIPMENT/MANUAL */
    private String sourceType;

    /** 来源业务主表ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceId;

    /** 来源业务明细ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceLineId;

    /** 来源业务单号快照 */
    private String sourceNoSnapshot;

    /** 公司ID，逻辑关联组织档案 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 场所/工厂ID，逻辑关联场所档案 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long siteId;

    /** 物料/产品ID，逻辑关联物料档案 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCodeSnapshot;

    /** 物料名称快照 */
    private String materialNameSnapshot;

    /** 供应商ID，逻辑关联供应商档案 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    /** 生产工单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productionOrderId;

    /** 生产工序任务ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productionOperationId;

    /** 关联项目ID（pm_project.id），NULL=未关联；下沉方案 A，仅显式入口可写，继承只认 productionOrderId 上游（PM-G67） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    /** 设备ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long equipmentId;

    /** 仓库ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseId;

    /** 库位ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long locationId;

    /** 物料/产品批次号 */
    private String batchNo;

    /** 待检批量 */
    private BigDecimal lotQty;

    /** 检验方案版本ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inspectionPlanId;

    /** 优先级：LOW/NORMAL/HIGH/URGENT */
    private String priority;

    /** 状态：PENDING/ASSIGNED/IN_PROGRESS/COMPLETED/CANCELLED */
    private String taskStatus;

    /** 计划检验时间 */
    private Date plannedAt;

    /** 要求完成时间 */
    private Date dueAt;

    /** 主检验人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long assignedTo;

    /** 分配时间 */
    private Date assignedAt;

    /** 不合格是否自动冻结：1是0否；V1.0默认1 */
    private Integer autoHoldOnFail;

    /** 最近一次检验执行单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long latestOrderId;

    /** 任务完成时间 */
    private Date completedAt;

    /** 取消原因 */
    private String cancelReason;

    /** 创建人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long createdBy;

    /** 创建时间 */
    private Date createdAt;

    /** 更新人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long updatedBy;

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

    public String getTaskNo()
    {
        return taskNo;
    }

    public void setTaskNo(String taskNo)
    {
        this.taskNo = taskNo;
    }

    public String getInspectionType()
    {
        return inspectionType;
    }

    public void setInspectionType(String inspectionType)
    {
        this.inspectionType = inspectionType;
    }

    public String getSourceType()
    {
        return sourceType;
    }

    public void setSourceType(String sourceType)
    {
        this.sourceType = sourceType;
    }

    public Long getSourceId()
    {
        return sourceId;
    }

    public void setSourceId(Long sourceId)
    {
        this.sourceId = sourceId;
    }

    public Long getSourceLineId()
    {
        return sourceLineId;
    }

    public void setSourceLineId(Long sourceLineId)
    {
        this.sourceLineId = sourceLineId;
    }

    public String getSourceNoSnapshot()
    {
        return sourceNoSnapshot;
    }

    public void setSourceNoSnapshot(String sourceNoSnapshot)
    {
        this.sourceNoSnapshot = sourceNoSnapshot;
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

    public Long getProductionOperationId()
    {
        return productionOperationId;
    }

    public void setProductionOperationId(Long productionOperationId)
    {
        this.productionOperationId = productionOperationId;
    }

    public Long getProjectId()
    {
        return projectId;
    }

    public void setProjectId(Long projectId)
    {
        this.projectId = projectId;
    }

    public Long getEquipmentId()
    {
        return equipmentId;
    }

    public void setEquipmentId(Long equipmentId)
    {
        this.equipmentId = equipmentId;
    }

    public Long getWarehouseId()
    {
        return warehouseId;
    }

    public void setWarehouseId(Long warehouseId)
    {
        this.warehouseId = warehouseId;
    }

    public Long getLocationId()
    {
        return locationId;
    }

    public void setLocationId(Long locationId)
    {
        this.locationId = locationId;
    }

    public String getBatchNo()
    {
        return batchNo;
    }

    public void setBatchNo(String batchNo)
    {
        this.batchNo = batchNo;
    }

    public BigDecimal getLotQty()
    {
        return lotQty;
    }

    public void setLotQty(BigDecimal lotQty)
    {
        this.lotQty = lotQty;
    }

    public Long getInspectionPlanId()
    {
        return inspectionPlanId;
    }

    public void setInspectionPlanId(Long inspectionPlanId)
    {
        this.inspectionPlanId = inspectionPlanId;
    }

    public String getPriority()
    {
        return priority;
    }

    public void setPriority(String priority)
    {
        this.priority = priority;
    }

    public String getTaskStatus()
    {
        return taskStatus;
    }

    public void setTaskStatus(String taskStatus)
    {
        this.taskStatus = taskStatus;
    }

    public Date getPlannedAt()
    {
        return plannedAt;
    }

    public void setPlannedAt(Date plannedAt)
    {
        this.plannedAt = plannedAt;
    }

    public Date getDueAt()
    {
        return dueAt;
    }

    public void setDueAt(Date dueAt)
    {
        this.dueAt = dueAt;
    }

    public Long getAssignedTo()
    {
        return assignedTo;
    }

    public void setAssignedTo(Long assignedTo)
    {
        this.assignedTo = assignedTo;
    }

    public Date getAssignedAt()
    {
        return assignedAt;
    }

    public void setAssignedAt(Date assignedAt)
    {
        this.assignedAt = assignedAt;
    }

    public Integer getAutoHoldOnFail()
    {
        return autoHoldOnFail;
    }

    public void setAutoHoldOnFail(Integer autoHoldOnFail)
    {
        this.autoHoldOnFail = autoHoldOnFail;
    }

    public Long getLatestOrderId()
    {
        return latestOrderId;
    }

    public void setLatestOrderId(Long latestOrderId)
    {
        this.latestOrderId = latestOrderId;
    }

    public Date getCompletedAt()
    {
        return completedAt;
    }

    public void setCompletedAt(Date completedAt)
    {
        this.completedAt = completedAt;
    }

    public String getCancelReason()
    {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason)
    {
        this.cancelReason = cancelReason;
    }

    public Long getCreatedBy()
    {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy)
    {
        this.createdBy = createdBy;
    }

    public Date getCreatedAt()
    {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt)
    {
        this.createdAt = createdAt;
    }

    public Long getUpdatedBy()
    {
        return updatedBy;
    }

    public void setUpdatedBy(Long updatedBy)
    {
        this.updatedBy = updatedBy;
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
