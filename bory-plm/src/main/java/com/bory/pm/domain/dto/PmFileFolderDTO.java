package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 文件目录新建/重命名请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmFileFolderDTO
{
    /** 项目ID（重命名时不使用） */
    private Long projectId;
    /** 父文件夹ID，空表示项目根目录 */
    private Long parentFolderId;
    /** 文件夹名称 */
    @NotBlank(message = "文件夹名称不能为空")
    private String folderName;
    /** 目录类型：PROJECT/TASK/DELIVERABLE/TEMP，空默认 PROJECT */
    private String folderType;
    /** 排序 */
    private Integer sortOrder;
    /** 备注 */
    private String remark;

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getParentFolderId() { return parentFolderId; }
    public void setParentFolderId(Long parentFolderId) { this.parentFolderId = parentFolderId; }
    public String getFolderName() { return folderName; }
    public void setFolderName(String folderName) { this.folderName = folderName; }
    public String getFolderType() { return folderType; }
    public void setFolderType(String folderType) { this.folderType = folderType; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
