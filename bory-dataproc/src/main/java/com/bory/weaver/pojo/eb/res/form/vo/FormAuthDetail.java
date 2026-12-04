
package com.bory.weaver.pojo.eb.res.form.vo;

import java.io.Serializable;

public class FormAuthDetail
implements Serializable {
    private boolean isQuickEdit;
    private String objId;
    private boolean hasRight;
    private Integer autoSave;
    private String title;
    private String isExist;

    public boolean isQuickEdit() {
        return this.isQuickEdit;
    }

    public void setQuickEdit(boolean quickEdit) {
        this.isQuickEdit = quickEdit;
    }

    public String getObjId() {
        return this.objId;
    }

    public void setObjId(String objId) {
        this.objId = objId;
    }

    public boolean isHasRight() {
        return this.hasRight;
    }

    public void setHasRight(boolean hasRight) {
        this.hasRight = hasRight;
    }

    public Integer getAutoSave() {
        return this.autoSave;
    }

    public void setAutoSave(Integer autoSave) {
        this.autoSave = autoSave;
    }

    public String getTitle() {
        return this.title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getIsExist() {
        return this.isExist;
    }

    public void setIsExist(String isExist) {
        this.isExist = isExist;
    }
}

