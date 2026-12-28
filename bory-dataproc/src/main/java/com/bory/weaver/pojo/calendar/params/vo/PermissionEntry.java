
package com.bory.weaver.pojo.calendar.params.vo;

import java.io.Serializable;

public class PermissionEntry
implements Serializable {
    private String targetId;
    private Integer targetType;
    private Integer permissionType;

    public String getTargetId() {
        return this.targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }

    public Integer getTargetType() {
        return this.targetType;
    }

    public void setTargetType(Integer targetType) {
        this.targetType = targetType;
    }

    public Integer getPermissionType() {
        return this.permissionType;
    }

    public void setPermissionType(Integer permissionType) {
        this.permissionType = permissionType;
    }
}

