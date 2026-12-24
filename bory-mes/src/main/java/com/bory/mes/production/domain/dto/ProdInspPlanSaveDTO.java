package com.bory.mes.production.domain.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * 巡检计划保存入参
 * <p>
 * id 为空新建（planCode 由编码中心发号），非空修改（不改 planCode）。
 * baselineId 必填，服务端按基线回填 baselineName 快照；
 * 物料/工单快照以入参为准，服务端只做完整性校验。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class ProdInspPlanSaveDTO
{
    /** 计划ID（空=新建） */
    private Long id;

    /** 计划名称 */
    @NotBlank(message = "计划名称不能为空")
    private String planName;

    /** 计划类型（V1 固定 PRODUCT） */
    private String planType;

    /** 巡检对象类型（PROD_ORDER/MATERIAL） */
    @NotBlank(message = "巡检对象类型不能为空")
    @Pattern(regexp = "PROD_ORDER|MATERIAL", message = "巡检对象类型只支持生产工单（PROD_ORDER）或物料（MATERIAL）")
    private String targetType;

    /** 巡检对象主ID */
    @NotNull(message = "巡检对象不能为空")
    private Long targetId;

    /** 巡检对象编码快照 */
    private String targetCode;

    /** 巡检对象名称快照 */
    private String targetName;

    /** 关联产品/物料ID */
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 关联生产工单ID */
    private Long prodOrderId;

    /** 生产工单号快照 */
    private String prodOrderNo;

    /** 预留：生产工序ID */
    private Long processId;

    /** 预留：生产工序名称快照 */
    private String processName;

    /** 关联 QMS 检验方案ID（qm_inspection_plan.id，必填） */
    @NotNull(message = "检验方案不能为空")
    private Long baselineId;

    /** 检验方案名称快照（可空，服务端按方案回填） */
    private String baselineName;

    /** 时间规则：INTERVAL/FIXED_TIME/SHIFT */
    private String ruleType;

    /** 固定间隔数值 */
    private Integer intervalValue;

    /** 间隔单位：MINUTE/HOUR/DAY */
    private String intervalUnit;

    /** 每日固定时间点 JSON 数组 */
    private String fixedTimes;

    /** 班次编码 JSON 数组 */
    private String shiftCodes;

    /** 执行条件（V1 固定 CALENDAR） */
    private String execCondition;

    /** 首次执行基准时间 */
    private LocalDateTime firstExecTime;

    /** 生效开始日期 */
    private LocalDate effectiveStart;

    /** 生效结束日期（空=长期） */
    private LocalDate effectiveEnd;

    /** 允许延迟分钟数 */
    private Integer allowDelayMinutes;

    /** 分配方式：USER/ROLE */
    private String assignMode;

    /** 负责人ID */
    @NotNull(message = "计划负责人不能为空")
    private Long ownerId;

    /** 负责人姓名快照 */
    private String ownerName;

    /** 逾期策略：REMIND/ESCALATE */
    private String overduePolicy;

    /** 保存后的计划状态：DRAFT/ENABLED；空则保持原状态（新建默认 DRAFT） */
    private String planStatus;

    /** 备注 */
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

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

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
