package com.bory.pm.domain;

import com.fasterxml.jackson.annotation.JsonFormat;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import java.time.LocalDateTime;

/**
 * 项目BOM版本履历表
 *
 * @author bory
 * @date 2026-12-08
 */
@TableName("pm_project_bom_history")
public class PmProjectBomHistory extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    /** 项目ID */
    @TableField("project_id")
    private Long projectId;
    /** 唯一BOM主档ID */
    @TableField("bom_id")
    private Long bomId;
    /** 变更前版本 */
    @TableField("from_bom_version_id")
    private Long fromBomVersionId;
    /** 变更后版本 */
    @TableField("to_bom_version_id")
    private Long toBomVersionId;
    /** BOM单号快照（变更后版本落库，历史悬空引用时为空，Q118） */
    @TableField("bom_no")
    private String bomNo;
    /** 变更前BOM版本号快照（源版本已删时为空，Q118） */
    @TableField("from_bom_version")
    private String fromBomVersion;
    /** 变更后BOM版本号快照（Q118） */
    @TableField("to_bom_version")
    private String toBomVersion;
    /** 关联项目变更单号 */
    @TableField("change_no")
    private String changeNo;
    /** 版本变更原因 */
    @TableField("change_reason")
    private String changeReason;
    /** 变更人 */
    @TableField("changed_by")
    private Long changedBy;
    /** 变更时间 */
    @TableField("changed_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime changedAt;
    /** 链路追踪ID */
    @TableField("trace_id")
    private String traceId;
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
    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }
    public Long getFromBomVersionId() { return fromBomVersionId; }
    public void setFromBomVersionId(Long fromBomVersionId) { this.fromBomVersionId = fromBomVersionId; }
    public Long getToBomVersionId() { return toBomVersionId; }
    public void setToBomVersionId(Long toBomVersionId) { this.toBomVersionId = toBomVersionId; }
    public String getBomNo() { return bomNo; }
    public void setBomNo(String bomNo) { this.bomNo = bomNo; }
    public String getFromBomVersion() { return fromBomVersion; }
    public void setFromBomVersion(String fromBomVersion) { this.fromBomVersion = fromBomVersion; }
    public String getToBomVersion() { return toBomVersion; }
    public void setToBomVersion(String toBomVersion) { this.toBomVersion = toBomVersion; }
    public String getChangeNo() { return changeNo; }
    public void setChangeNo(String changeNo) { this.changeNo = changeNo; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public Long getChangedBy() { return changedBy; }
    public void setChangedBy(Long changedBy) { this.changedBy = changedBy; }
    public LocalDateTime getChangedAt() { return changedAt; }
    public void setChangedAt(LocalDateTime changedAt) { this.changedAt = changedAt; }
    public String getTraceId() { return traceId; }
    public void setTraceId(String traceId) { this.traceId = traceId; }
    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
