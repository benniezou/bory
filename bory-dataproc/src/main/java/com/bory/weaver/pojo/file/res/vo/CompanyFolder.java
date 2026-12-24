
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;

public class CompanyFolder
implements Serializable {
    private String id;
    private String name;
    private DocCreator creator;
    private String type;
    private String path;
    private boolean deleted;
    private String namePath;
    private Integer sequence;
    private boolean transformFolderName;
    private Long departmentId;
    private boolean permissionFromChild;
    private Integer sourceType;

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

    public DocCreator getCreator() {
        return this.creator;
    }

    public void setCreator(DocCreator creator) {
        this.creator = creator;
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

    public String getNamePath() {
        return this.namePath;
    }

    public void setNamePath(String namePath) {
        this.namePath = namePath;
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
}

