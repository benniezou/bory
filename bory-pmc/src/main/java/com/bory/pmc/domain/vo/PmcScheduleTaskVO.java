package com.bory.pmc.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;

import com.bory.pmc.domain.PmcScheduleTask;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 排程任务 VO（任务行出参 + 排程引擎的内部读法载体）
 * <p>
 * 出参字段与 PmcScheduleTask 一一对应；嵌套静态类是跨表只读查询
 * （{@code PmcScheduleSourceMapper} / {@code PmcScheduleTaskMapper} 自定义 SQL）的结果行形态，
 * 只为把文件数收敛在切片边界内，均按「只读事实」使用，不回写。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcScheduleTaskVO
{
    /** 主键ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 排程计划ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planId;

    /** 行号（10步进） */
    private Integer lineNo;

    /** 来源MPS明细行ID */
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
    private BigDecimal scheduleQty;

    /** 车间/产线地点ID */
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

    /** 同产线同日排程顺序号（10步进） */
    private Integer sequenceNo;

    /** 排程优先级（1-9，1最高） */
    private Integer priority;

    /** 已建生产工单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productionOrderId;

    /** 已建生产工单号快照 */
    private String productionOrderNo;

    /** 任务状态：PENDING/ORDERED/RELEASED/IN_PROGRESS/COMPLETED/CANCELLED */
    private String taskStatus;

    /** 备注 */
    private String remark;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date gmtCreate;

    public static PmcScheduleTaskVO of(PmcScheduleTask task)
    {
        PmcScheduleTaskVO vo = new PmcScheduleTaskVO();
        vo.setId(task.getId());
        vo.setPlanId(task.getPlanId());
        vo.setLineNo(task.getLineNo());
        vo.setMpsLineId(task.getMpsLineId());
        vo.setMaterialId(task.getMaterialId());
        vo.setMaterialCode(task.getMaterialCode());
        vo.setMaterialName(task.getMaterialName());
        vo.setSpecModel(task.getSpecModel());
        vo.setBaseUnitId(task.getBaseUnitId());
        vo.setBaseUom(task.getBaseUom());
        vo.setScheduleQty(task.getScheduleQty());
        vo.setWorkshopSiteId(task.getWorkshopSiteId());
        vo.setWorkshopSiteCode(task.getWorkshopSiteCode());
        vo.setWorkshopSiteName(task.getWorkshopSiteName());
        vo.setPlanStartDate(task.getPlanStartDate());
        vo.setPlanEndDate(task.getPlanEndDate());
        vo.setSequenceNo(task.getSequenceNo());
        vo.setPriority(task.getPriority());
        vo.setProductionOrderId(task.getProductionOrderId());
        vo.setProductionOrderNo(task.getProductionOrderNo());
        vo.setTaskStatus(task.getTaskStatus());
        vo.setRemark(task.getRemark());
        vo.setCreateBy(task.getCreateBy());
        vo.setGmtCreate(task.getGmtCreate());
        return vo;
    }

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

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public Date getGmtCreate() { return gmtCreate; }
    public void setGmtCreate(Date gmtCreate) { this.gmtCreate = gmtCreate; }

    /**
     * MPS 行的需求最高优先级（pmc_mps_demand_rel → pmc_demand_line → pmc_demand 取 MIN(priority)）
     */
    public static class MpsLinePriority
    {
        /** MPS 明细行ID */
        private Long mpsLineId;

        /** 关联需求单最高优先级（1 最高） */
        private Integer priority;

        public Long getMpsLineId() { return mpsLineId; }
        public void setMpsLineId(Long mpsLineId) { this.mpsLineId = mpsLineId; }

        public Integer getPriority() { return priority; }
        public void setPriority(Integer priority) { this.priority = priority; }
    }

    /**
     * 物料×车间的历史工单命中数（production_order 聚合，取最常用车间）
     */
    public static class MaterialWorkshopHit
    {
        /** 物料ID（production_order.product_id） */
        private Long materialId;

        /** 车间地点ID */
        private Long workshopSiteId;

        /** 历史工单数 */
        private Integer hitCount;

        public Long getMaterialId() { return materialId; }
        public void setMaterialId(Long materialId) { this.materialId = materialId; }

        public Long getWorkshopSiteId() { return workshopSiteId; }
        public void setWorkshopSiteId(Long workshopSiteId) { this.workshopSiteId = workshopSiteId; }

        public Integer getHitCount() { return hitCount; }
        public void setHitCount(Integer hitCount) { this.hitCount = hitCount; }
    }

    /**
     * 独立排程行的物料快照
     */
    public static class MaterialSnapshot
    {
        /** 物料ID */
        private Long materialId;

        /** 物料编码 */
        private String materialCode;

        /** 物料名称 */
        private String materialName;

        /** 规格型号 */
        private String specModel;

        /** 基本计量单位ID */
        private Long baseUnitId;

        /** 基本单位名称（字典 erp_material_unit 的 dict_label） */
        private String baseUom;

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
    }

    /**
     * 计划的任务计数（列表补数）
     */
    public static class PlanTaskCount
    {
        /** 排程计划ID */
        private Long planId;

        /** 有效任务数（不含 CANCELLED） */
        private Integer taskCount;

        /** 已建单任务数（ORDERED 及以后） */
        private Integer orderedCount;

        public Long getPlanId() { return planId; }
        public void setPlanId(Long planId) { this.planId = planId; }

        public Integer getTaskCount() { return taskCount; }
        public void setTaskCount(Integer taskCount) { this.taskCount = taskCount; }

        public Integer getOrderedCount() { return orderedCount; }
        public void setOrderedCount(Integer orderedCount) { this.orderedCount = orderedCount; }
    }

    /**
     * 车间×日期的任务占用行（负荷视图，均摊口径见 Mapper XML）
     */
    public static class DailyLoadRow
    {
        /** 车间地点ID */
        private Long siteId;

        /** 日期 */
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate loadDate;

        /** 当日占用量（覆盖任务按天数均摊后求和） */
        private BigDecimal taskQty;

        /** 覆盖当日的任务数 */
        private Integer taskCount;

        public Long getSiteId() { return siteId; }
        public void setSiteId(Long siteId) { this.siteId = siteId; }

        public LocalDate getLoadDate() { return loadDate; }
        public void setLoadDate(LocalDate loadDate) { this.loadDate = loadDate; }

        public BigDecimal getTaskQty() { return taskQty; }
        public void setTaskQty(BigDecimal taskQty) { this.taskQty = taskQty; }

        public Integer getTaskCount() { return taskCount; }
        public void setTaskCount(Integer taskCount) { this.taskCount = taskCount; }
    }
}
