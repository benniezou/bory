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
 * 项目品质关联表
 *
 * @author bory
 * @date 2026-12-08
 */
@TableName("pm_project_qa_link")
public class PmProjectQaLink extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    /** 项目ID */
    @TableField("project_id")
    private Long projectId;
    /** 试制记录ID */
    @TableField("prototype_id")
    private Long prototypeId;
    /** 品质检验批次ID */
    @TableField("insp_lot_id")
    private Long inspLotId;
    /** 检验关联类型 */
    @TableField("link_type")
    private String linkType;
    /** 检验任务单号快照（关联时自 bory-qms qm_inspection_task.task_no 落库，Q118） */
    @TableField("insp_task_no")
    private String inspTaskNo;
    /** 关联时间 */
    @TableField("linked_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime linkedAt;
    /** 关联人 */
    @TableField("linked_by")
    private Long linkedBy;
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
    public Long getPrototypeId() { return prototypeId; }
    public void setPrototypeId(Long prototypeId) { this.prototypeId = prototypeId; }
    public Long getInspLotId() { return inspLotId; }
    public void setInspLotId(Long inspLotId) { this.inspLotId = inspLotId; }
    public String getLinkType() { return linkType; }
    public void setLinkType(String linkType) { this.linkType = linkType; }
    public String getInspTaskNo() { return inspTaskNo; }
    public void setInspTaskNo(String inspTaskNo) { this.inspTaskNo = inspTaskNo; }
    public LocalDateTime getLinkedAt() { return linkedAt; }
    public void setLinkedAt(LocalDateTime linkedAt) { this.linkedAt = linkedAt; }
    public Long getLinkedBy() { return linkedBy; }
    public void setLinkedBy(Long linkedBy) { this.linkedBy = linkedBy; }
    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
