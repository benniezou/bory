package com.bory.pmc.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 生产任务排程明细，对应数据库表 pmc_schedule_task
 * <p>
 * 一行 = 「某物料某数量在某车间某日开工到完工」。落 productionOrderId 表示已建单：
 * 只建 DRAFT 工单，何时下达由计划员决定（下达会立刻锁库存，且 MRP 只消费未结案工单）。
 * sequenceNo 是同产线同日的先后顺序，供产能占用与冲突展示使用。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("pmc_schedule_task")
public class PmcScheduleTask extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @NotNull(message = "排程任务ID不能为空")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 排程计划ID（pmc_schedule_plan.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planId;

    /** 行号（10步进） */
    private Integer lineNo;

    /** 来源MPS明细行ID（pmc_mps_line.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long mpsLineId;

    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 规格型号快照 */
    private String specModel;

    /** 基本计量单位ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 排程数量 */
    @DecimalMin(value = "0", inclusive = false, message = "排程数量必须大于 0")
    private BigDecimal scheduleQty;

    /** 车间/产线地点ID（site.id，primary_usage=PRODUCTION） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long workshopSiteId;

    /** 车间/产线编码快照 */
    private String workshopSiteCode;

    /** 车间/产线名称快照 */
    private String workshopSiteName;

    /** 计划开工日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate planStartDate;

    /** 计划完工日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate planEndDate;

    /** 同产线同日的排程顺序号（10步进） */
    private Integer sequenceNo;

    /** 排程优先级（1-9，1最高） */
    private Integer priority;

    /** 已建生产工单ID（production_order.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productionOrderId;

    /** 已建生产工单号快照 */
    private String productionOrderNo;

    /** 任务状态：字典 erp_pmc_schedule_task_status（PENDING/ORDERED/RELEASED/IN_PROGRESS/COMPLETED/CANCELLED） */
    private String taskStatus;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getMpsLineId() { return mpsLineId; }
    public void setMpsLineId(Long mpsLineId) { this.mpsLineId = mpsLineId; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public Long getBaseUnitId() { return baseUnitId; }
    public void setBaseUnitId(Long baseUnitId) { this.baseUnitId = baseUnitId; }

    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }

    public BigDecimal getScheduleQty() { return scheduleQty; }
    public void setScheduleQty(BigDecimal scheduleQty) { this.scheduleQty = scheduleQty; }

    public Long getWorkshopSiteId() { return workshopSiteId; }
    public void setWorkshopSiteId(Long workshopSiteId) { this.workshopSiteId = workshopSiteId; }

    public String getWorkshopSiteCode() { return workshopSiteCode; }
    public void setWorkshopSiteCode(String workshopSiteCode) { this.workshopSiteCode = workshopSiteCode; }

    public String getWorkshopSiteName() { return workshopSiteName; }
    public void setWorkshopSiteName(String workshopSiteName) { this.workshopSiteName = workshopSiteName; }

    public LocalDate getPlanStartDate() { return planStartDate; }
    public void setPlanStartDate(LocalDate planStartDate) { this.planStartDate = planStartDate; }

    public LocalDate getPlanEndDate() { return planEndDate; }
    public void setPlanEndDate(LocalDate planEndDate) { this.planEndDate = planEndDate; }

    public Integer getSequenceNo() { return sequenceNo; }
    public void setSequenceNo(Integer sequenceNo) { this.sequenceNo = sequenceNo; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public Long getProductionOrderId() { return productionOrderId; }
    public void setProductionOrderId(Long productionOrderId) { this.productionOrderId = productionOrderId; }

    public String getProductionOrderNo() { return productionOrderNo; }
    public void setProductionOrderNo(String productionOrderNo) { this.productionOrderNo = productionOrderNo; }

    public String getTaskStatus() { return taskStatus; }
    public void setTaskStatus(String taskStatus) { this.taskStatus = taskStatus; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
