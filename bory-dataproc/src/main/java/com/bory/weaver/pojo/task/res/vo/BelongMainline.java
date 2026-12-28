
package com.bory.weaver.pojo.task.res.vo;

import java.io.Serializable;

public class BelongMainline
implements Serializable {
    private boolean delete;
    private boolean lockable;
    private String id;
    private boolean locked;
    private Integer deleteType;
    private boolean finished;
    private String updateTime;

    public boolean isDelete() {
        return this.delete;
    }

    public void setDelete(boolean delete) {
        this.delete = delete;
    }

    public boolean isLockable() {
        return this.lockable;
    }

    public void setLockable(boolean lockable) {
        this.lockable = lockable;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public boolean isLocked() {
        return this.locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public Integer getDeleteType() {
        return this.deleteType;
    }

    public void setDeleteType(Integer deleteType) {
        this.deleteType = deleteType;
    }

    public boolean isFinished() {
        return this.finished;
    }

    public void setFinished(boolean finished) {
        this.finished = finished;
    }

    public String getUpdateTime() {
        return this.updateTime;
    }

    public void setUpdateTime(String updateTime) {
        this.updateTime = updateTime;
    }
}

