package com.bory.mes.production.domain;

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
 * 生产巡检计划，对应数据库表 prod_insp_plan
 * <p>
 * 定义「对什么对象、按什么时间规则、用哪套检验标准」周期性巡检：
 * 对象与标准均落编码/名称快照，主档改名不影响已生成任务；
 * 时间规则三选一（INTERVAL/FIXED_TIME/SHIFT），由排程服务每分钟扫描生成任务。
 * 计划编号由编码中心 PROD_INSP_PLAN 发号，启用/编辑/停用写变更历史快照。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("prod_insp_plan")
public class ProdInspPlan extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 计划编号（编码中心 PROD_INSP_PLAN 发号） */
    private String planCode;

    /** 计划名称 */
    private String planName;

    /** 计划类型：字典 prod_insp_plan_type（V1 固定 PRODUCT） */
    private String planType;

    /** 巡检对象类型：字典 prod_insp_target_type（V1 开放 PROD_ORDER/MATERIAL） */
    private String targetType;

    /** 巡检对象主ID（生产工单ID/物料ID） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long targetId;

    /** 巡检对象编码快照 */
    private String targetCode;

    /** 巡检对象名称快照 */
    private String targetName;

    /** 关联产品/物料ID（material.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 关联生产工单ID（production_order.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long prodOrderId;

    /** 生产工单号快照 */
    private String prodOrderNo;

    /** 预留：生产工序ID（V1 无工序主档） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long processId;

    /** 预留：生产工序名称快照 */
    private String processName;

    /** 关联 QMS 检验方案ID（qm_inspection_plan.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baselineId;

    /** 检验方案名称快照 */
    private String baselineName;

    /** 时间规则：字典 prod_insp_rule_type（INTERVAL/FIXED_TIME/SHIFT） */
    private String ruleType;

    /** 固定间隔数值（ruleType=INTERVAL 必填） */
    private Integer intervalValue;

    /** 间隔单位：字典 prod_insp_interval_unit（MINUTE/HOUR/DAY） */
    private String intervalUnit;

    /** 每日固定时间点 JSON 数组（ruleType=FIXED_TIME 必填） */
    private String fixedTimes;

    /** 班次编码 JSON 数组（ruleType=SHIFT 必填） */
    private String shiftCodes;

    /** 执行条件：CALENDAR 自然时间 */
    private String execCondition;

    /** 首次执行基准时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime firstExecTime;

    /** 计划生效开始日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveStart;

    /** 计划生效结束日期（空=长期有效） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveEnd;

    /** 允许延迟分钟数（超过标记逾期） */
    private Integer allowDelayMinutes;

    /** 任务分配方式：字典 prod_insp_assign_mode（USER/ROLE） */
    private String assignMode;

    /** 计划/默认执行负责人ID（sys_user.user_id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    /** 负责人姓名快照 */
    private String ownerName;

    /** 逾期策略：字典 prod_insp_overdue_policy（REMIND/ESCALATE） */
    private String overduePolicy;

    /** 计划状态：字典 prod_insp_plan_status（DRAFT/ENABLED/DISABLED） */
    private String planStatus;

    /** 最近一次已排程生成到的时间点 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastScheduledAt;

    /** 预计下一次执行时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime nextScheduledAt;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getPlanCode() { return planCode; }
    public void setPlanCode(String planCode) { this.planCode = planCode; }

    public String getPlanName() { return planName; }
    public void setPlanName(String planName) { this.planName = planName; }

    public String getPlanType() { return planType; }
    public void setPlanType(String planType) { this.planType = planType; }

    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }

    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }

    public String getTargetCode() { return targetCode; }
    public void setTargetCode(String targetCode) { this.targetCode = targetCode; }

    public String getTargetName() { return targetName; }
    public void setTargetName(String targetName) { this.targetName = targetName; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public Long getProdOrderId() { return prodOrderId; }
    public void setProdOrderId(Long prodOrderId) { this.prodOrderId = prodOrderId; }

    public String getProdOrderNo() { return prodOrderNo; }
    public void setProdOrderNo(String prodOrderNo) { this.prodOrderNo = prodOrderNo; }

    public Long getProcessId() { return processId; }
    public void setProcessId(Long processId) { this.processId = processId; }

    public String getProcessName() { return processName; }
    public void setProcessName(String processName) { this.processName = processName; }

    public Long getBaselineId() { return baselineId; }
    public void setBaselineId(Long baselineId) { this.baselineId = baselineId; }

    public String getBaselineName() { return baselineName; }
    public void setBaselineName(String baselineName) { this.baselineName = baselineName; }

    public String getRuleType() { return ruleType; }
    public void setRuleType(String ruleType) { this.ruleType = ruleType; }

    public Integer getIntervalValue() { return intervalValue; }
    public void setIntervalValue(Integer intervalValue) { this.intervalValue = intervalValue; }

    public String getIntervalUnit() { return intervalUnit; }
    public void setIntervalUnit(String intervalUnit) { this.intervalUnit = intervalUnit; }

    public String getFixedTimes() { return fixedTimes; }
    public void setFixedTimes(String fixedTimes) { this.fixedTimes = fixedTimes; }

    public String getShiftCodes() { return shiftCodes; }
    public void setShiftCodes(String shiftCodes) { this.shiftCodes = shiftCodes; }

    public String getExecCondition() { return execCondition; }
    public void setExecCondition(String execCondition) { this.execCondition = execCondition; }

    public LocalDateTime getFirstExecTime() { return firstExecTime; }
    public void setFirstExecTime(LocalDateTime firstExecTime) { this.firstExecTime = firstExecTime; }

    public LocalDate getEffectiveStart() { return effectiveStart; }
    public void setEffectiveStart(LocalDate effectiveStart) { this.effectiveStart = effectiveStart; }

    public LocalDate getEffectiveEnd() { return effectiveEnd; }
    public void setEffectiveEnd(LocalDate effectiveEnd) { this.effectiveEnd = effectiveEnd; }

    public Integer getAllowDelayMinutes() { return allowDelayMinutes; }
    public void setAllowDelayMinutes(Integer allowDelayMinutes) { this.allowDelayMinutes = allowDelayMinutes; }

    public String getAssignMode() { return assignMode; }
    public void setAssignMode(String assignMode) { this.assignMode = assignMode; }

    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }

    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }

    public String getOverduePolicy() { return overduePolicy; }
    public void setOverduePolicy(String overduePolicy) { this.overduePolicy = overduePolicy; }

    public String getPlanStatus() { return planStatus; }
    public void setPlanStatus(String planStatus) { this.planStatus = planStatus; }

    public LocalDateTime getLastScheduledAt() { return lastScheduledAt; }
    public void setLastScheduledAt(LocalDateTime lastScheduledAt) { this.lastScheduledAt = lastScheduledAt; }

    public LocalDateTime getNextScheduledAt() { return nextScheduledAt; }
    public void setNextScheduledAt(LocalDateTime nextScheduledAt) { this.nextScheduledAt = nextScheduledAt; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
