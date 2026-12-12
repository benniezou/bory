package com.bory.pmc.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 主生产计划，对应数据库表 pmc_mps_plan
 * <p>
 * MPS 是产销平衡层，净需求口径与 MRP 不同：MRP 故意只把 mrp_suggestion_id 非空的工单算作
 * 可分配供应（销售/手工工单产出属履约交付），MPS 必须自己把「全部未结案工单剩余产出」计入供应。
 * 计划号 MPS-YYYYMM-XXXXX 由编码中心 PMC_MPS_PLAN 发号；重算只覆盖 DRAFT 状态的行。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("pmc_mps_plan")
public class PmcMpsPlan extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** MPS计划号（MPS-YYYYMM-XXXXX，编码中心 PMC_MPS_PLAN 发号） */
    private String planNo;

    /** 计划名称 */
    @NotBlank(message = "计划名称不能为空")
    private String planName;

    /** 计划期间类型：字典 erp_pmc_mps_period_type（WEEK/MONTH） */
    @Pattern(regexp = "\\s*(?i:WEEK|MONTH)?\\s*", message = "计划期间类型只能是 WEEK 或 MONTH")
    private String periodType;

    /** 展望期开始日期 */
    @NotNull(message = "展望期开始与结束日期不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate horizonStart;

    /** 展望期结束日期 */
    @NotNull(message = "展望期开始与结束日期不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate horizonEnd;

    /** 计划状态：字典 erp_pmc_mps_plan_status（DRAFT/APPROVED/RELEASED/CLOSED/CANCELLED）；
     * 流转 DRAFT→APPROVED→RELEASED→CLOSED，DRAFT/APPROVED/RELEASED 可 CANCELLED */
    private String status;

    /** 审核人 */
    private String approvedBy;

    /** 审核时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime approvedTime;

    /** 下达（RELEASED）操作人 */
    private String releasedBy;

    /** 下达（RELEASED）时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime releasedTime;

    /** 关闭（CLOSED）操作人 */
    private String closedBy;

    /** 关闭（CLOSED）时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime closedTime;

    /** 取消（CANCELLED）操作人 */
    private String cancelledBy;

    /** 取消（CANCELLED）时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime cancelledTime;

    /** 取消原因 */
    private String cancelReason;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getPlanNo() { return planNo; }
    public void setPlanNo(String planNo) { this.planNo = planNo; }

    public String getPlanName() { return planName; }
    public void setPlanName(String planName) { this.planName = planName; }

    public String getPeriodType() { return periodType; }
    public void setPeriodType(String periodType) { this.periodType = periodType; }

    public LocalDate getHorizonStart() { return horizonStart; }
    public void setHorizonStart(LocalDate horizonStart) { this.horizonStart = horizonStart; }

    public LocalDate getHorizonEnd() { return horizonEnd; }
    public void setHorizonEnd(LocalDate horizonEnd) { this.horizonEnd = horizonEnd; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }

    public LocalDateTime getApprovedTime() { return approvedTime; }
    public void setApprovedTime(LocalDateTime approvedTime) { this.approvedTime = approvedTime; }

    public String getReleasedBy() { return releasedBy; }
    public void setReleasedBy(String releasedBy) { this.releasedBy = releasedBy; }

    public LocalDateTime getReleasedTime() { return releasedTime; }
    public void setReleasedTime(LocalDateTime releasedTime) { this.releasedTime = releasedTime; }

    public String getClosedBy() { return closedBy; }
    public void setClosedBy(String closedBy) { this.closedBy = closedBy; }

    public LocalDateTime getClosedTime() { return closedTime; }
    public void setClosedTime(LocalDateTime closedTime) { this.closedTime = closedTime; }

    public String getCancelledBy() { return cancelledBy; }
    public void setCancelledBy(String cancelledBy) { this.cancelledBy = cancelledBy; }

    public LocalDateTime getCancelledTime() { return cancelledTime; }
    public void setCancelledTime(LocalDateTime cancelledTime) { this.cancelledTime = cancelledTime; }

    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
