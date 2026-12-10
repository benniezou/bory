package com.bory.pmc.domain.vo;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.bory.pmc.domain.PmcSchedulePlan;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 排程计划 VO（列表/详情出参）
 * <p>
 * mpsPlanNo 为来源 MPS 计划号补数（独立排程为空）；taskCount/orderedCount 来自任务表聚合；
 * 详情接口额外挂 tasks（列表接口不装填，避免大计划行爆炸）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcSchedulePlanVO
{
    /** 主键ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 排程计划号（SCH-YYYYMM-XXXXX） */
    private String planNo;

    /** 排程计划名称 */
    private String planName;

    /** 来源MPS计划ID（空=独立排程） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long mpsPlanId;

    /** 来源MPS计划号（补数） */
    private String mpsPlanNo;

    /** 排程展望期开始 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate horizonStart;

    /** 排程展望期结束 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate horizonEnd;

    /** 排程状态：DRAFT/PUBLISHED/CLOSED */
    private String status;

    /** 发布人 */
    private String publishedBy;

    /** 发布时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime publishedTime;

    /** 有效任务数（不含 CANCELLED） */
    private Integer taskCount;

    /** 已建单任务数 */
    private Integer orderedCount;

    /** 备注 */
    private String remark;

    /** 创建者 */
    private String createBy;

    /** 任务明细（仅详情接口返回） */
    private List<PmcScheduleTaskVO> tasks = new ArrayList<>();

    public static PmcSchedulePlanVO of(PmcSchedulePlan plan)
    {
        PmcSchedulePlanVO vo = new PmcSchedulePlanVO();
        vo.setId(plan.getId());
        vo.setPlanNo(plan.getPlanNo());
        vo.setPlanName(plan.getPlanName());
        vo.setMpsPlanId(plan.getMpsPlanId());
        vo.setHorizonStart(plan.getHorizonStart());
        vo.setHorizonEnd(plan.getHorizonEnd());
        vo.setStatus(plan.getStatus());
        vo.setPublishedBy(plan.getPublishedBy());
        vo.setPublishedTime(plan.getPublishedTime());
        vo.setRemark(plan.getRemark());
        vo.setCreateBy(plan.getCreateBy());
        return vo;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getPlanNo() { return planNo; }
    public void setPlanNo(String planNo) { this.planNo = planNo; }

    public String getPlanName() { return planName; }
    public void setPlanName(String planName) { this.planName = planName; }

    public Long getMpsPlanId() { return mpsPlanId; }
    public void setMpsPlanId(Long mpsPlanId) { this.mpsPlanId = mpsPlanId; }

    public String getMpsPlanNo() { return mpsPlanNo; }
    public void setMpsPlanNo(String mpsPlanNo) { this.mpsPlanNo = mpsPlanNo; }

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

    public Integer getTaskCount() { return taskCount; }
    public void setTaskCount(Integer taskCount) { this.taskCount = taskCount; }

    public Integer getOrderedCount() { return orderedCount; }
    public void setOrderedCount(Integer orderedCount) { this.orderedCount = orderedCount; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public List<PmcScheduleTaskVO> getTasks() { return tasks; }
    public void setTasks(List<PmcScheduleTaskVO> tasks) { this.tasks = tasks; }
}
