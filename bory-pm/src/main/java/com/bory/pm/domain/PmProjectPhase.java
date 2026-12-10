package com.bory.pm.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 项目阶段表
 *
 * @author bory
 * @date 2026-12-08
 */
@TableName("pm_project_phase")
public class PmProjectPhase extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    /** 项目ID */
    @TableField("project_id")
    private Long projectId;
    /** 阶段编码 */
    @TableField("phase_code")
    private String phaseCode;
    /** 阶段名称 */
    @TableField("phase_name")
    private String phaseName;
    /** 阶段顺序 */
    @TableField("phase_order")
    private Integer phaseOrder;
    /** 阶段状态 */
    @TableField("status")
    private String status;
    /** 计划开始 */
    @TableField("planned_start_date")
    private LocalDate plannedStartDate;
    /** 计划结束 */
    @TableField("planned_end_date")
    private LocalDate plannedEndDate;
    /** 实际开始 */
    @TableField("actual_start_date")
    private LocalDate actualStartDate;
    /** 实际结束 */
    @TableField("actual_end_date")
    private LocalDate actualEndDate;
    /** 阶段负责人，可跨部门 */
    @TableField("owner_user_id")
    private Long ownerUserId;
    /** 阶段进度0-100 */
    @TableField("progress_percent")
    private BigDecimal progressPercent;
    /** 是否需要阶段评审 */
    @TableField("gate_required")
    private Integer gateRequired;
    /** 阶段评审结果 */
    @TableField("gate_result")
    private String gateResult;
    /** 阶段评审说明 */
    @TableField("gate_remark")
    private String gateRemark;
    /** 阶段完成条件 */
    @TableField("completion_criteria")
    private String completionCriteria;
    /** 阶段完成后是否允许进入下一阶段，由评审结果及业务规则计算 */
    @TableField("allow_next_phase")
    private Integer allowNextPhase;
    /** 更新者姓名 */
    @TableField(value = "update_by_name", fill = FieldFill.INSERT_UPDATE)
    private String updateByName;
    /** 乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突) */
    @Version
    @TableField("version")
    private Integer version;
    /** 删除标志(0存在 2删除) */
    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public String getPhaseCode() { return phaseCode; }
    public void setPhaseCode(String phaseCode) { this.phaseCode = phaseCode; }
    public String getPhaseName() { return phaseName; }
    public void setPhaseName(String phaseName) { this.phaseName = phaseName; }
    public Integer getPhaseOrder() { return phaseOrder; }
    public void setPhaseOrder(Integer phaseOrder) { this.phaseOrder = phaseOrder; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDate getPlannedStartDate() { return plannedStartDate; }
    public void setPlannedStartDate(LocalDate plannedStartDate) { this.plannedStartDate = plannedStartDate; }
    public LocalDate getPlannedEndDate() { return plannedEndDate; }
    public void setPlannedEndDate(LocalDate plannedEndDate) { this.plannedEndDate = plannedEndDate; }
    public LocalDate getActualStartDate() { return actualStartDate; }
    public void setActualStartDate(LocalDate actualStartDate) { this.actualStartDate = actualStartDate; }
    public LocalDate getActualEndDate() { return actualEndDate; }
    public void setActualEndDate(LocalDate actualEndDate) { this.actualEndDate = actualEndDate; }
    public Long getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(Long ownerUserId) { this.ownerUserId = ownerUserId; }
    public BigDecimal getProgressPercent() { return progressPercent; }
    public void setProgressPercent(BigDecimal progressPercent) { this.progressPercent = progressPercent; }
    public Integer getGateRequired() { return gateRequired; }
    public void setGateRequired(Integer gateRequired) { this.gateRequired = gateRequired; }
    public String getGateResult() { return gateResult; }
    public void setGateResult(String gateResult) { this.gateResult = gateResult; }
    public String getGateRemark() { return gateRemark; }
    public void setGateRemark(String gateRemark) { this.gateRemark = gateRemark; }
    public String getCompletionCriteria() { return completionCriteria; }
    public void setCompletionCriteria(String completionCriteria) { this.completionCriteria = completionCriteria; }
    public Integer getAllowNextPhase() { return allowNextPhase; }
    public void setAllowNextPhase(Integer allowNextPhase) { this.allowNextPhase = allowNextPhase; }
    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
