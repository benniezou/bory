package com.bory.gad.base.role.dto;

import java.util.List;

/** 角色权限整单配置请求：全量替换该角色现有权限（按 permissionCode 去重）。 */
public class RolePermissionAssignRequest {

    private List<RolePermissionItem> items;

    public List<RolePermissionItem> getItems() { return items; }
    public void setItems(List<RolePermissionItem> items) { this.items = items; }
}
