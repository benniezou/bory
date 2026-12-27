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
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

/**
 * 项目任务与交付物关系（pm_task_deliverable，pm-spec §1.4）
 * <p>
 * 四关系 PRODUCES/CONTRIBUTES/USES/VERIFIES（A03 §8.1 终值）；primary_flag 防一条交付物
 * 被多任务重复计入完成进度（完成规则④）。一期 (task_id, deliverable_id) 两列联合唯一
 * （AUDIT-002 §六；并存两种关系需求出现时唯一键扩三列，pm-spec §9 C6）。
 *
 * @author bory
 * @date 2026-12-27
 */
@TableName("pm_task_deliverable")
public class TaskDeliverable extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    /** 项目任务ID（pm_project_task.id） */
    @TableField("task_id")
    private Long taskId;
    /** 交付物主档ID（pm_project_deliverable.id） */
    @TableField("deliverable_id")
    private Long deliverableId;
    /** 关系类型：PRODUCES/CONTRIBUTES/USES/VERIFIES */
    @TableField("relation_type")
    private String relationType;
    /** 进度归属主关系标志（仅 PRODUCES 且 primary 参与任务完成判定） */
    @TableField("primary_flag")
    private Integer primaryFlag;
    /** 关联建立人账号（服务端写入，入参只读） */
    @TableField("linked_by")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String linkedBy;
    /** 关联建立时间 */
    @TableField("linked_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime linkedAt;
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
    public Long getDeliverableId() { return deliverableId; }
    public void setDeliverableId(Long deliverableId) { this.deliverableId = deliverableId; }
    public String getRelationType() { return relationType; }
    public void setRelationType(String relationType) { this.relationType = relationType; }
    public Integer getPrimaryFlag() { return primaryFlag; }
    public void setPrimaryFlag(Integer primaryFlag) { this.primaryFlag = primaryFlag; }
    public String getLinkedBy() { return linkedBy; }
    public void setLinkedBy(String linkedBy) { this.linkedBy = linkedBy; }
    public LocalDateTime getLinkedAt() { return linkedAt; }
    public void setLinkedAt(LocalDateTime linkedAt) { this.linkedAt = linkedAt; }
    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
