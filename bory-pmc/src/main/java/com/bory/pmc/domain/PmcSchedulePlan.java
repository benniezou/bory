package com.bory.pmc.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 排程计划，对应数据库表 pmc_schedule_plan
 * <p>
 * 排程计划是「一段时间内的产能分配方案」，来源通常是已审核的 MPS 计划（mpsPlanId），
 * 也允许独立排程（mpsPlanId 为空，直接对已建但无排程的工单排产）。
 * 发布（PUBLISHED）后任务日期才视为对外承诺，变更需走 pmc_change_order。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("pmc_schedule_plan")
public class PmcSchedulePlan extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 排程计划号（SCH-YYYYMM-XXXXX，编码中心 PMC_SCHEDULE_PLAN 发号） */
    private String planNo;

    /** 排程计划名称 */
    private String planName;

    /** 来源MPS计划ID（pmc_mps_plan.id；空=独立排程） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long mpsPlanId;

    /** 排程展望期开始 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate horizonStart;

    /** 排程展望期结束 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate horizonEnd;

    /** 排程状态：字典 erp_pmc_schedule_plan_status（DRAFT/PUBLISHED/CLOSED） */
    private String status;

    /** 发布人 */
    private String publishedBy;

    /** 发布时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime publishedTime;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getPlanNo() { return planNo; }
    public void setPlanNo(String planNo) { this.planNo = planNo; }

    public String getPlanName() { return planName; }
    public void setPlanName(String planName) { this.planName = planName; }

    public Long getMpsPlanId() { return mpsPlanId; }
    public void setMpsPlanId(Long mpsPlanId) { this.mpsPlanId = mpsPlanId; }

    public LocalDate getHorizonStart() { return horizonStart; }
    public void setHorizonStart(LocalDate horizonStart) { this.horizonStart = horizonStart; }

    public LocalDate getHorizonEnd() { return horizonEnd; }
    public void setHorizonEnd(LocalDate horizonEnd) { this.horizonEnd = horizonEnd; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getPublishedBy() { return publishedBy; }
    public void setPublishedBy(String publishedBy) { this.publishedBy = publishedBy; }

    public LocalDateTime getPublishedTime() { return publishedTime; }
    public void setPublishedTime(LocalDateTime publishedTime) { this.publishedTime = publishedTime; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
