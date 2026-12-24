
package com.bory.weaver.pojo.eb.res.form.vo;

import java.io.Serializable;
import java.util.List;

public class FormSaveDataVo
implements Serializable {
    private Long dataId;
    private Long formId;
    private String module;
    private List<DataDetail> dataDetails;
    private boolean newLayout;
    private boolean optionNoFindIgnore;

    public Long getDataId() {
        return this.dataId;
    }

    public void setDataId(Long dataId) {
        this.dataId = dataId;
    }

    public Long getFormId() {
        return this.formId;
    }

    public void setFormId(Long formId) {
        this.formId = formId;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public List<DataDetail> getDataDetails() {
        return this.dataDetails;
    }

    public void setDataDetails(List<DataDetail> dataDetails) {
        this.dataDetails = dataDetails;
    }

    public boolean isNewLayout() {
        return this.newLayout;
    }

    public void setNewLayout(boolean newLayout) {
        this.newLayout = newLayout;
    }

    public boolean isOptionNoFindIgnore() {
        return this.optionNoFindIgnore;
    }

    public void setOptionNoFindIgnore(boolean optionNoFindIgnore) {
        this.optionNoFindIgnore = optionNoFindIgnore;
    }
}

