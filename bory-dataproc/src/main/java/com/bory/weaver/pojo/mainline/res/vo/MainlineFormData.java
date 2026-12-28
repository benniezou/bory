
package com.bory.weaver.pojo.mainline.res.vo;

import java.io.Serializable;
import java.util.List;

public class MainlineFormData
implements Serializable {
    private String id;
    private FormData formData;
    private MainlineFormField formField;
    private String createTime;
    private List<DeleteOption> deleteOptions;
    private Integer deleteType;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public FormData getFormData() {
        return this.formData;
    }

    public void setFormData(FormData formData) {
        this.formData = formData;
    }

    public MainlineFormField getFormField() {
        return this.formField;
    }

    public void setFormField(MainlineFormField formField) {
        this.formField = formField;
    }

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public List<DeleteOption> getDeleteOptions() {
        return this.deleteOptions;
    }

    public void setDeleteOptions(List<DeleteOption> deleteOptions) {
        this.deleteOptions = deleteOptions;
    }

    public Integer getDeleteType() {
        return this.deleteType;
    }

    public void setDeleteType(Integer deleteType) {
        this.deleteType = deleteType;
    }
}

