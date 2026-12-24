package com.bory.gad.base.role.dto;

/** 角色权限配置项：权限编码格式 gad:&lt;域&gt;:&lt;功能&gt;:&lt;动作&gt;。 */
public class RolePermissionItem {

    private String domainCode;

    private String functionCode;

    private String actionCode;

    private String permissionCode;

    private String permissionName;

    public String getDomainCode() { return domainCode; }
    public void setDomainCode(String domainCode) { this.domainCode = domainCode; }
    public String getFunctionCode() { return functionCode; }
    public void setFunctionCode(String functionCode) { this.functionCode = functionCode; }
    public String getActionCode() { return actionCode; }
    public void setActionCode(String actionCode) { this.actionCode = actionCode; }
    public String getPermissionCode() { return permissionCode; }
    public void setPermissionCode(String permissionCode) { this.permissionCode = permissionCode; }
    public String getPermissionName() { return permissionName; }
    public void setPermissionName(String permissionName) { this.permissionName = permissionName; }
}
