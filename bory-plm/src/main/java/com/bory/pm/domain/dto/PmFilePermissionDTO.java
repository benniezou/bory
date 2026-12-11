package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/**
 * 文件授权请求（授权对象 × 资源 × 权限码）
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmFilePermissionDTO
{
    /** 项目ID */
    @NotNull(message = "项目ID不能为空")
    private Long projectId;
    /** 授权对象类型：USER/DEPT/ROLE（字典 erp_pm_file_target_type） */
    @NotBlank(message = "不支持的授权对象类型")
    @Pattern(regexp = "USER|DEPT|ROLE", message = "不支持的授权对象类型")
    private String targetType;
    /** 授权对象ID */
    @NotNull(message = "授权对象ID不能为空")
    private Long targetId;
    /** 资源类型：FILE/FOLDER（字典 erp_pm_file_resource_type） */
    @NotBlank(message = "不支持的资源类型")
    @Pattern(regexp = "FILE|FOLDER", message = "不支持的资源类型")
    private String resourceType;
    /** 资源ID */
    @NotNull(message = "资源ID不能为空")
    private Long resourceId;
    /** 权限码：VIEW/DOWNLOAD/EDIT/MANAGE */
    @NotBlank(message = "不支持的权限码")
    @Pattern(regexp = "VIEW|DOWNLOAD|EDIT|MANAGE", message = "不支持的权限码")
    private String permissionCode;
    /** 授权有效期，空表示长期有效 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expiresAt;
    /** 备注 */
    private String remark;

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    public String getResourceType() { return resourceType; }
    public void setResourceType(String resourceType) { this.resourceType = resourceType; }
    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
    public String getPermissionCode() { return permissionCode; }
    public void setPermissionCode(String permissionCode) { this.permissionCode = permissionCode; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
