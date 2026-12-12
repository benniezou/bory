package com.bory.pmc.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 排程任务「执行状态聚合」看板行（BORY-12-0173，只读）。
 * <p>
 * 同时充当跨域只读 SQL（{@code PmcScheduleExecSourceMapper}）的结果行形态：
 * 事实字段（任务快照 + production_order / production_work_report / production_order_material
 * 聚合值）由 SQL 填充，派生字段（execStatus / 各比率 / 偏差 / 超期）由服务层
 * {@code PmcScheduleExecRules} 统一计算——本切片不再新增第二套状态判定实现。
 * </p>
 * <p>
 * 为什么不回写 {@code task_status}：让 MES 工单事件反向写 pmc 表会重新引入刚收口掉的
 * 跨域写耦合（MES 耦合收口批次），且存量回写点缺失无法保证不漏；只读聚合以工单/报工
 * 事实为准，天然与来源系统一致。{@code taskStatus} 保留原列原义供对照，不被覆盖。
 * </p>
 * <p>
 * 空值纪律：未建单（production_order_id 为空）或关联工单已软删/丢失时，所有工单侧
 * 事实与派生比率为 null（不静默当 0）；分母为 0/null 的比率一律 null。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
public class PmcScheduleExecVO
{
    /** 排程任务ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long taskId;

    /** 排程计划ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planId;

    /** 任务行号 */
    private Integer lineNo;

    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 排程数量（pmc_schedule_task.schedule_qty） */
    private BigDecimal scheduleQty;

    /** 车间地点ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long workshopSiteId;

    /** 车间编码快照 */
    private String workshopSiteCode;

    /** 车间名称快照 */
    private String workshopSiteName;

    /** 计划开工日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate planStartDate;

    /** 计划完工日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate planEndDate;

    /** 任务状态存量列原值（字典 erp_pmc_schedule_task_status；本切片不回写、仅作对照） */
    private String taskStatus;

    /** 已建生产工单ID（空 = 尚未建单） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productionOrderId;

    /** 已建生产工单号快照 */
    private String productionOrderNo;

    /** 工单状态（production_order.mo_status；未建单或工单软删/丢失为 null） */
    private String moStatus;

    /** 工单计划量（production_order.plan_qty；未关联为 null） */
    private BigDecimal moPlanQty;

    /** 工单完工量（production_order.completed_qty；未关联为 null） */
    private BigDecimal moCompletedQty;

    /** 工单废料量（production_order.scrap_qty；未关联为 null） */
    private BigDecimal moScrapQty;

    /** 报工合格量合计（production_work_report.qualified_qty 按单聚合；无报工为 null） */
    private BigDecimal reportQualifiedQty;

    /** 报工报废量合计（production_work_report.scrap_qty 按单聚合；无报工为 null，与合格量分列） */
    private BigDecimal reportScrapQty;

    /** 报工工时合计（production_work_report.work_hours 按单聚合；无报工为 null） */
    private BigDecimal reportWorkHours;

    /** 工单需求量合计（production_order_material.required_qty 按单聚合；无关联为 null） */
    private BigDecimal materialRequiredQty;

    /** 工单领料量合计（production_order_material.issued_qty 按单聚合；无关联为 null） */
    private BigDecimal materialIssuedQty;

    /**
     * 派生执行状态（字典 erp_pmc_schedule_task_status 取值域内）：
     * PENDING/ORDERED/RELEASED/IN_PROGRESS/COMPLETED/CANCELLED；
     * 工单状态出现字典外值时为 null（不静默归类，orderMissing/partialCompleted 标记另列）
     */
    private String execStatus;

    /** 建单关联丢失：production_order_id 非空但关联不到有效工单（已软删/被物理清理） */
    private Boolean orderMissing;

    /** 工单部分完工（mo_status = PARTIAL_COMPLETED；execStatus 仍归 IN_PROGRESS） */
    private Boolean partialCompleted;

    /** 完工进度 = moCompletedQty / scheduleQty（4 位小数；未建单或分母 0/null 为 null） */
    private BigDecimal progressRate;

    /** 工单口径完工进度 = moCompletedQty / moPlanQty（4 位小数；分母 0/null 为 null） */
    private BigDecimal orderProgressRate;

    /** 数量偏差 = moCompletedQty - scheduleQty（6 位小数；任一为空为 null） */
    private BigDecimal qtyDeviation;

    /** 超产：moCompletedQty > moPlanQty（未关联或任一为空为 null，不静默当未超产） */
    private Boolean overPlan;

    /** 报工合格率 = reportQualifiedQty / (reportQualifiedQty + reportScrapQty)（4 位小数；无报工或分母 0 为 null） */
    private BigDecimal passRate;

    /** 领料达成率 = materialIssuedQty / materialRequiredQty（4 位小数；无关联行或分母 0 为 null） */
    private BigDecimal issueRate;

    /** 是否超期：派生状态非 COMPLETED/CANCELLED/未知 且计划完工日已过（事实不足为 null） */
    private Boolean overdue;

    /** 超期天数（overdue 非 true 时为 null） */
    private Integer overdueDays;

    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }

    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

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

    public String getTaskStatus() { return taskStatus; }
    public void setTaskStatus(String taskStatus) { this.taskStatus = taskStatus; }

    public Long getProductionOrderId() { return productionOrderId; }
    public void setProductionOrderId(Long productionOrderId) { this.productionOrderId = productionOrderId; }

    public String getProductionOrderNo() { return productionOrderNo; }
    public void setProductionOrderNo(String productionOrderNo) { this.productionOrderNo = productionOrderNo; }

    public String getMoStatus() { return moStatus; }
    public void setMoStatus(String moStatus) { this.moStatus = moStatus; }

    public BigDecimal getMoPlanQty() { return moPlanQty; }
    public void setMoPlanQty(BigDecimal moPlanQty) { this.moPlanQty = moPlanQty; }

    public BigDecimal getMoCompletedQty() { return moCompletedQty; }
    public void setMoCompletedQty(BigDecimal moCompletedQty) { this.moCompletedQty = moCompletedQty; }

    public BigDecimal getMoScrapQty() { return moScrapQty; }
    public void setMoScrapQty(BigDecimal moScrapQty) { this.moScrapQty = moScrapQty; }

    public BigDecimal getReportQualifiedQty() { return reportQualifiedQty; }
    public void setReportQualifiedQty(BigDecimal reportQualifiedQty) { this.reportQualifiedQty = reportQualifiedQty; }

    public BigDecimal getReportScrapQty() { return reportScrapQty; }
    public void setReportScrapQty(BigDecimal reportScrapQty) { this.reportScrapQty = reportScrapQty; }

    public BigDecimal getReportWorkHours() { return reportWorkHours; }
    public void setReportWorkHours(BigDecimal reportWorkHours) { this.reportWorkHours = reportWorkHours; }

    public BigDecimal getMaterialRequiredQty() { return materialRequiredQty; }
    public void setMaterialRequiredQty(BigDecimal materialRequiredQty) { this.materialRequiredQty = materialRequiredQty; }

    public BigDecimal getMaterialIssuedQty() { return materialIssuedQty; }
    public void setMaterialIssuedQty(BigDecimal materialIssuedQty) { this.materialIssuedQty = materialIssuedQty; }

    public String getExecStatus() { return execStatus; }
    public void setExecStatus(String execStatus) { this.execStatus = execStatus; }

    public Boolean getOrderMissing() { return orderMissing; }
    public void setOrderMissing(Boolean orderMissing) { this.orderMissing = orderMissing; }

    public Boolean getPartialCompleted() { return partialCompleted; }
    public void setPartialCompleted(Boolean partialCompleted) { this.partialCompleted = partialCompleted; }

    public BigDecimal getProgressRate() { return progressRate; }
    public void setProgressRate(BigDecimal progressRate) { this.progressRate = progressRate; }

    public BigDecimal getOrderProgressRate() { return orderProgressRate; }
    public void setOrderProgressRate(BigDecimal orderProgressRate) { this.orderProgressRate = orderProgressRate; }

    public BigDecimal getQtyDeviation() { return qtyDeviation; }
    public void setQtyDeviation(BigDecimal qtyDeviation) { this.qtyDeviation = qtyDeviation; }

    public Boolean getOverPlan() { return overPlan; }
    public void setOverPlan(Boolean overPlan) { this.overPlan = overPlan; }

    public BigDecimal getPassRate() { return passRate; }
    public void setPassRate(BigDecimal passRate) { this.passRate = passRate; }

    public BigDecimal getIssueRate() { return issueRate; }
    public void setIssueRate(BigDecimal issueRate) { this.issueRate = issueRate; }

    public Boolean getOverdue() { return overdue; }
    public void setOverdue(Boolean overdue) { this.overdue = overdue; }

    public Integer getOverdueDays() { return overdueDays; }
    public void setOverdueDays(Integer overdueDays) { this.overdueDays = overdueDays; }
}
