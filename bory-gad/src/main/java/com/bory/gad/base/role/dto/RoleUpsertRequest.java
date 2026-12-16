package com.bory.gad.base.role.dto;

/**
 * GAD 角色新建/修改请求。
 *
 * <p>角色定义为全局数据（gad_role 无 company_id 列）；companyId 仅用于审计与幂等记录归属，
 * 与批次 0 各业务单据保持一致的前端传参口径。角色编码创建后不可修改。
 */
public class RoleUpsertRequest {

    private Long id;

    private Long companyId;

    private String roleCode;

    private String roleName;

    private String roleCategory;

    private String description;

    /** 来源类型：GAD（默认）/ HRM_POSITION；创建后不可修改。 */
    private String sourceType;

    /** 来源岗位ID（HRM_POSITION 时使用）。 */
    private Long sourceId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getRoleCode() { return roleCode; }
    public void setRoleCode(String roleCode) { this.roleCode = roleCode; }
    public String getRoleName() { return roleName; }
    public void setRoleName(String roleName) { this.roleName = roleName; }
    public String getRoleCategory() { return roleCategory; }
    public void setRoleCategory(String roleCategory) { this.roleCategory = roleCategory; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
}
