
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;

public class FolderData
implements Serializable {
    private String id;
    private String name;
    private FolderParent parent;
    private String type;
    private String path;
    private boolean deleted;
    private Integer sequence;
    private boolean transformFolderName;
    private Long departmentId;
    private boolean permissionFromChild;
    private Integer sourceType;
    private Integer deleteType;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public FolderParent getParent() {
        return this.parent;
    }

    public void setParent(FolderParent parent) {
        this.parent = parent;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getPath() {
        return this.path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public boolean isDeleted() {
        return this.deleted;
    }

    public void setDeleted(boolean deleted) {
        this.deleted = deleted;
    }

    public Integer getSequence() {
        return this.sequence;
    }

    public void setSequence(Integer sequence) {
        this.sequence = sequence;
    }

    public boolean isTransformFolderName() {
        return this.transformFolderName;
    }

    public void setTransformFolderName(boolean transformFolderName) {
        this.transformFolderName = transformFolderName;
    }

    public Long getDepartmentId() {
        return this.departmentId;
    }

    public void setDepartmentId(Long departmentId) {
        this.departmentId = departmentId;
    }

    public boolean isPermissionFromChild() {
        return this.permissionFromChild;
    }

    public void setPermissionFromChild(boolean permissionFromChild) {
        this.permissionFromChild = permissionFromChild;
    }

    public Integer getSourceType() {
        return this.sourceType;
    }

    public void setSourceType(Integer sourceType) {
        this.sourceType = sourceType;
    }

    public Integer getDeleteType() {
        return this.deleteType;
    }

    public void setDeleteType(Integer deleteType) {
        this.deleteType = deleteType;
    }
}

