
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;

public class FolderParent
implements Serializable {
    private String id;
    private boolean deleted;
    private boolean transformFolderName;
    private boolean permissionFromChild;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public boolean isDeleted() {
        return this.deleted;
    }

    public void setDeleted(boolean deleted) {
        this.deleted = deleted;
    }

    public boolean isTransformFolderName() {
        return this.transformFolderName;
    }

    public void setTransformFolderName(boolean transformFolderName) {
        this.transformFolderName = transformFolderName;
    }

    public boolean isPermissionFromChild() {
        return this.permissionFromChild;
    }

    public void setPermissionFromChild(boolean permissionFromChild) {
        this.permissionFromChild = permissionFromChild;
    }
}

