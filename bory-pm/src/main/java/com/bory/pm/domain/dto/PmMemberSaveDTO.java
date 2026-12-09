package com.bory.pm.domain.dto;

import java.time.LocalDate;

/**
 * 项目成员新增/编辑请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmMemberSaveDTO
{
    /** 编辑时必填 */
    private Long id;
    /** 编辑时必填（乐观锁） */
    private Integer version;
    /** 新增时必填 */
    private Long projectId;
    /** 新增时必填 */
    private Long userId;
    /** 字典 erp_pm_project_member_role，不传取字典默认值（PM） */
    private String roleCode;
    private String responsibility;
    /** 是否主要成员：1 是 / 0 否 */
    private Integer isPrimary;
    /** 不传默认当天 */
    private LocalDate joinDate;
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getRoleCode() { return roleCode; }
    public void setRoleCode(String roleCode) { this.roleCode = roleCode; }
    public String getResponsibility() { return responsibility; }
    public void setResponsibility(String responsibility) { this.responsibility = responsibility; }
    public Integer getIsPrimary() { return isPrimary; }
    public void setIsPrimary(Integer isPrimary) { this.isPrimary = isPrimary; }
    public LocalDate getJoinDate() { return joinDate; }
    public void setJoinDate(LocalDate joinDate) { this.joinDate = joinDate; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
