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
 * 项目文件业务关联表
 *
 * @author bory
 * @date 2026-12-08
 */
@TableName("pm_file_relation")
public class PmFileRelation extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    /** 项目ID */
    @TableField("project_id")
    private Long projectId;
    /** 文件ID */
    @TableField("file_id")
    private Long fileId;
    /** 业务对象类型 */
    @TableField("object_type")
    private String objectType;
    /** 业务对象ID */
    @TableField("object_id")
    private Long objectId;
    /** 文件关系类型 */
    @TableField("relation_type")
    private String relationType;
    /** 是否主文件 */
    @TableField("is_primary")
    private Integer isPrimary;
    /** 关联人 */
    @TableField("linked_by")
    private Long linkedBy;
    /** 关联时间 */
    @TableField("linked_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime linkedAt;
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
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    public String getObjectType() { return objectType; }
    public void setObjectType(String objectType) { this.objectType = objectType; }
    public Long getObjectId() { return objectId; }
    public void setObjectId(Long objectId) { this.objectId = objectId; }
    public String getRelationType() { return relationType; }
    public void setRelationType(String relationType) { this.relationType = relationType; }
    public Integer getIsPrimary() { return isPrimary; }
    public void setIsPrimary(Integer isPrimary) { this.isPrimary = isPrimary; }
    public Long getLinkedBy() { return linkedBy; }
    public void setLinkedBy(Long linkedBy) { this.linkedBy = linkedBy; }
    public LocalDateTime getLinkedAt() { return linkedAt; }
    public void setLinkedAt(LocalDateTime linkedAt) { this.linkedAt = linkedAt; }
    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
