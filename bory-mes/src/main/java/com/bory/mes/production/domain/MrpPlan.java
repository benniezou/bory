package com.bory.mes.production.domain;

import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * MRP 计划主档，对应数据库表 mrp_plan
 * <p>
 * 计划号 MP-YYYYMM-XXXXX 由编码中心 MRP_PLAN 发号。计划只描述「跑什么需求」，
 * 一次点击运算生成一条 mrp_plan_run 批次；running_run_id 非空即视为运算中（并发闸门），
 * latest_run_id 指向最近一次成功批次。本期 plan_type 固定 STANDARD，
 * horizon_start/horizon_end 为展望期预留列，不参与运算过滤。
 * 停用（INACTIVE）的计划禁止运算；有批次记录的计划禁止删除，保证历史不悬空。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("mrp_plan")
public class MrpPlan extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 计划编号（MP-YYYYMM-XXXXX，编码中心 MRP_PLAN 发号） */
    private String planNo;

    /** 计划名称 */
    @NotBlank(message = "计划名称不能为空")
    @Size(max = 128, message = "计划名称不能超过 128 个字符")
    private String planName;

    /** 计划类型（预留，本期固定 STANDARD） */
    private String planType;

    /** 展望期开始（预留，可空） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate horizonStart;

    /** 展望期结束（预留，可空） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate horizonEnd;

    /** 正在执行的批次ID（非空即运算中，作并发闸门） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long runningRunId;

    /** 最近一次成功批次ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long latestRunId;

    /** 状态：字典 erp_mrp_plan_status（ACTIVE/INACTIVE） */
    private String status;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getPlanNo() { return planNo; }
    public void setPlanNo(String planNo) { this.planNo = planNo; }

    public String getPlanName() { return planName; }
    public void setPlanName(String planName) { this.planName = planName; }

    public String getPlanType() { return planType; }
    public void setPlanType(String planType) { this.planType = planType; }

    public LocalDate getHorizonStart() { return horizonStart; }
    public void setHorizonStart(LocalDate horizonStart) { this.horizonStart = horizonStart; }

    public LocalDate getHorizonEnd() { return horizonEnd; }
    public void setHorizonEnd(LocalDate horizonEnd) { this.horizonEnd = horizonEnd; }

    public Long getRunningRunId() { return runningRunId; }
    public void setRunningRunId(Long runningRunId) { this.runningRunId = runningRunId; }

    public Long getLatestRunId() { return latestRunId; }
    public void setLatestRunId(Long latestRunId) { this.latestRunId = latestRunId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
