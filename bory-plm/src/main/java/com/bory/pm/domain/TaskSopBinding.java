package com.bory.pm.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/**
 * 项目任务与 SOP 版本绑定（pm_task_sop_binding，pm-spec §1.2）
 * <p>
 * 绑定状态 ACTIVE/RELEASED/SUPERSEDED：有效期内唯一由生成列 active_binding_key 保证
 * （实体不声明生成列，照 pm_project_deliverable.active_flag 模式）。
 * 基线冻结动作写 sop_version_id + frozen_at/frozen_by；换版必须走 SUPERSEDED 留痕
 * （旧行置 SUPERSEDED + 新行 ACTIVE），不允许静默改 ACTIVE 行的 sop_version_id（PM-68 校验⑬）。
 *
 * @author bory
 * @date 2026-12-27
 */
@TableName("pm_task_sop_binding")
public class TaskSopBinding extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    /** 项目任务ID（pm_project_task.id） */
    @TableField("task_id")
    private Long taskId;
    /** SOP 主档ID（bory-sop 模块尚未建立，仅存 ID；引用校验走 SopReferenceReader 端口） */
    @TableField("sop_id")
    private Long sopId;
    /** 锁定的 SOP 版本行ID；基线冻结时写入，冻结前可空 */
    @TableField("sop_version_id")
    private Long sopVersionId;
    /** 绑定用途（如 EXECUTE/REFERENCE） */
    @TableField("binding_purpose")
    private String bindingPurpose;
    /** 是否必须执行前确认 */
    @TableField("required_flag")
    private Integer requiredFlag;
    /** 是否需要执行人确认 ack */
    @TableField("ack_required")
    private Integer ackRequired;
    /** 绑定原因 */
    @TableField("binding_reason")
    private String bindingReason;
    /** 绑定状态：ACTIVE/RELEASED/SUPERSEDED */
    @TableField("binding_status")
    private String bindingStatus;
    /** 基线冻结时间 */
    @TableField("frozen_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime frozenAt;
    /** 冻结操作人账号 */
    @TableField("frozen_by")
    private String frozenBy;
    /** 更新者姓名 */
    @TableField(value = "update_by_name", fill = FieldFill.INSERT_UPDATE)
    private String updateByName;
    /** 乐观锁版本号 */
    @Version
    @TableField("version")
    private Integer version;
    /** 删除标志(0存在 2删除) */
    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Long getSopId() { return sopId; }
    public void setSopId(Long sopId) { this.sopId = sopId; }
    public Long getSopVersionId() { return sopVersionId; }
    public void setSopVersionId(Long sopVersionId) { this.sopVersionId = sopVersionId; }
    public String getBindingPurpose() { return bindingPurpose; }
    public void setBindingPurpose(String bindingPurpose) { this.bindingPurpose = bindingPurpose; }
    public Integer getRequiredFlag() { return requiredFlag; }
    public void setRequiredFlag(Integer requiredFlag) { this.requiredFlag = requiredFlag; }
    public Integer getAckRequired() { return ackRequired; }
    public void setAckRequired(Integer ackRequired) { this.ackRequired = ackRequired; }
    public String getBindingReason() { return bindingReason; }
    public void setBindingReason(String bindingReason) { this.bindingReason = bindingReason; }
    public String getBindingStatus() { return bindingStatus; }
    public void setBindingStatus(String bindingStatus) { this.bindingStatus = bindingStatus; }
    public LocalDateTime getFrozenAt() { return frozenAt; }
    public void setFrozenAt(LocalDateTime frozenAt) { this.frozenAt = frozenAt; }
    public String getFrozenBy() { return frozenBy; }
    public void setFrozenBy(String frozenBy) { this.frozenBy = frozenBy; }
    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
