package com.bory.production.domain;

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
 * 生产巡检任务，对应数据库表 prod_insp_task
 * <p>
 * 由排程服务按 plan + 时间点生成，schedule_unique_key（{planId}_{yyyyMMddHHmm}）
 * 唯一索引兜底并发防重；plan_snapshot_json 保留生成时的计划规则。
 * 生命周期状态 task_status 与逾期标识 is_overdue 相互独立：
 * 逾期只打标记不改状态，取消/完成才流转生命周期。
 * 提交时若有不合格项，联动品保模块生成 quality_ncr 并回写 qc_ncr_id/qc_ncr_no。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("prod_insp_task")
public class ProdInspTask extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 任务编号（编码中心 PROD_INSP_TASK 发号） */
    private String taskNo;

    /** 排程唯一防重键（{planId}_{yyyyMMddHHmm}） */
    private String scheduleUniqueKey;

    /** 来源巡检计划ID（prod_insp_plan.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planId;

    /** 计划编号快照 */
    private String planCode;

    /** 计划名称快照 */
    private String planName;

    /** 任务生成时的计划规则与对象快照 JSON */
    private String planSnapshotJson;

    /** 任务类型：字典 prod_insp_plan_type */
    private String taskType;

    /** 产品/物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 产品编码快照 */
    private String materialCode;

    /** 产品名称快照 */
    private String materialName;

    /** 生产工单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long prodOrderId;

    /** 生产工单号快照 */
    private String prodOrderNo;

    /** 预留：生产工序ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long processId;

    /** 预留：生产工序名称快照 */
    private String processName;

    /** 检验标准ID（quality_baseline.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baselineId;

    /** 计划执行时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime scheduledAt;

    /** 最晚允许完成时间（scheduledAt + allowDelayMinutes） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime deadlineAt;

    /** 是否逾期（独立于生命周期状态：0正常 1已逾期） */
    private String isOverdue;

    /** 指定/当前执行人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inspectorId;

    /** 执行人姓名 */
    private String inspectorName;

    /** 任务状态：字典 prod_insp_task_status（PENDING/IN_PROGRESS/COMPLETED/CANCELLED） */
    private String taskStatus;

    /** 实际开始执行时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startedAt;

    /** 实际提交完成时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime completedAt;

    /** 业务结论：字典 prod_insp_biz_result（NONE/PASS/FAIL） */
    private String bizResult;

    /** 预留：关联质量检验批ID（IPQC 不落 quality_insp_lot） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long qcInspId;

    /** 预留：关联质量检验单号快照 */
    private String qcInspNo;

    /** 不合格时关联NCR单据ID（quality_ncr.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long qcNcrId;

    /** 关联NCR单号快照 */
    private String qcNcrNo;

    /** 现场执行备注/异常总述 */
    private String execRemark;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTaskNo() { return taskNo; }
    public void setTaskNo(String taskNo) { this.taskNo = taskNo; }

    public String getScheduleUniqueKey() { return scheduleUniqueKey; }
    public void setScheduleUniqueKey(String scheduleUniqueKey) { this.scheduleUniqueKey = scheduleUniqueKey; }

    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }

    public String getPlanCode() { return planCode; }
    public void setPlanCode(String planCode) { this.planCode = planCode; }

    public String getPlanName() { return planName; }
    public void setPlanName(String planName) { this.planName = planName; }

    public String getPlanSnapshotJson() { return planSnapshotJson; }
    public void setPlanSnapshotJson(String planSnapshotJson) { this.planSnapshotJson = planSnapshotJson; }

    public String getTaskType() { return taskType; }
    public void setTaskType(String taskType) { this.taskType = taskType; }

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

    public LocalDateTime getScheduledAt() { return scheduledAt; }
    public void setScheduledAt(LocalDateTime scheduledAt) { this.scheduledAt = scheduledAt; }

    public LocalDateTime getDeadlineAt() { return deadlineAt; }
    public void setDeadlineAt(LocalDateTime deadlineAt) { this.deadlineAt = deadlineAt; }

    public String getIsOverdue() { return isOverdue; }
    public void setIsOverdue(String isOverdue) { this.isOverdue = isOverdue; }

    public Long getInspectorId() { return inspectorId; }
    public void setInspectorId(Long inspectorId) { this.inspectorId = inspectorId; }

    public String getInspectorName() { return inspectorName; }
    public void setInspectorName(String inspectorName) { this.inspectorName = inspectorName; }

    public String getTaskStatus() { return taskStatus; }
    public void setTaskStatus(String taskStatus) { this.taskStatus = taskStatus; }

    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }

    public String getBizResult() { return bizResult; }
    public void setBizResult(String bizResult) { this.bizResult = bizResult; }

    public Long getQcInspId() { return qcInspId; }
    public void setQcInspId(Long qcInspId) { this.qcInspId = qcInspId; }

    public String getQcInspNo() { return qcInspNo; }
    public void setQcInspNo(String qcInspNo) { this.qcInspNo = qcInspNo; }

    public Long getQcNcrId() { return qcNcrId; }
    public void setQcNcrId(Long qcNcrId) { this.qcNcrId = qcNcrId; }

    public String getQcNcrNo() { return qcNcrNo; }
    public void setQcNcrNo(String qcNcrNo) { this.qcNcrNo = qcNcrNo; }

    public String getExecRemark() { return execRemark; }
    public void setExecRemark(String execRemark) { this.execRemark = execRemark; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
