package com.bory.mes.production.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * ESOP 执行主记录（mes_esop_execution，规格 §3.2.5）——四值主状态，挂报工两键。
 * <p>
 * 挂接键 report_id + operation_seq（与 match 同键口径）；production_work_report 只读引用，
 * 任何态不回写产量（四铁律）。uk(match_item_id, employee_id) 天然幂等（V11）；
 * 补录行 match_item_id=NULL 不参与该 uk，另用请求级幂等（实现说明）。
 * completion_rate 分母取快照锁定版本的必需步骤（V09，换版不改历史分母）；
 * step_snapshot_hash 冻结步骤清单防"步骤被换"。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@TableName("mes_esop_execution")
public class MesEsopExecution extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** Q7/D10 可空留痕（支持无匹配项补录） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long matchItemId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long reportId;

    private Integer operationSeq;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopId;

    /** 冻结的实际使用版本 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopVersionId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long workstationSiteId;
    private String equipmentCode;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moldId;

    /** IN_PROGRESS/COMPLETED/ABORTED/SUSPENDED */
    private String execStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime completeTime;

    /** 完成率（已完必需步骤/必需步骤×100） */
    private BigDecimal completionRate;

    private String stepSnapshotHash;

    /** WORKSTATION/MANUAL_SUPPLEMENT 等 */
    private String contextSource;

    @Version
    @TableField("version")
    private Integer version;

    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMatchItemId() { return matchItemId; }
    public void setMatchItemId(Long matchItemId) { this.matchItemId = matchItemId; }

    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }

    public Long getReportId() { return reportId; }
    public void setReportId(Long reportId) { this.reportId = reportId; }

    public Integer getOperationSeq() { return operationSeq; }
    public void setOperationSeq(Integer operationSeq) { this.operationSeq = operationSeq; }

    public Long getSopId() { return sopId; }
    public void setSopId(Long sopId) { this.sopId = sopId; }

    public Long getSopVersionId() { return sopVersionId; }
    public void setSopVersionId(Long sopVersionId) { this.sopVersionId = sopVersionId; }

    public Long getWorkstationSiteId() { return workstationSiteId; }
    public void setWorkstationSiteId(Long workstationSiteId) { this.workstationSiteId = workstationSiteId; }

    public String getEquipmentCode() { return equipmentCode; }
    public void setEquipmentCode(String equipmentCode) { this.equipmentCode = equipmentCode; }

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

    public String getExecStatus() { return execStatus; }
    public void setExecStatus(String execStatus) { this.execStatus = execStatus; }

    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }

    public LocalDateTime getCompleteTime() { return completeTime; }
    public void setCompleteTime(LocalDateTime completeTime) { this.completeTime = completeTime; }

    public BigDecimal getCompletionRate() { return completionRate; }
    public void setCompletionRate(BigDecimal completionRate) { this.completionRate = completionRate; }

    public String getStepSnapshotHash() { return stepSnapshotHash; }
    public void setStepSnapshotHash(String stepSnapshotHash) { this.stepSnapshotHash = stepSnapshotHash; }

    public String getContextSource() { return contextSource; }
    public void setContextSource(String contextSource) { this.contextSource = contextSource; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
