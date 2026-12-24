package com.bory.gad.base.role.vo;

import java.util.List;

/** 角色详情视图：角色主档 + 权限清单（按域/功能/动作排序）+ 数据范围（按域排序）。 */
public class RoleDetailVO {

    private RoleVO role;

    private List<RolePermissionVO> permissions;

    private List<RoleDataScopeVO> dataScopes;

    public RoleVO getRole() { return role; }
    public void setRole(RoleVO role) { this.role = role; }
    public List<RolePermissionVO> getPermissions() { return permissions; }
    public void setPermissions(List<RolePermissionVO> permissions) { this.permissions = permissions; }
    public List<RoleDataScopeVO> getDataScopes() { return dataScopes; }
    public void setDataScopes(List<RoleDataScopeVO> dataScopes) { this.dataScopes = dataScopes; }
}
