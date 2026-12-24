
package com.bory.weaver.pojo.user.res.vo;

import java.io.Serializable;
import java.util.List;

public class DataDetails
implements Serializable {
    private String content;
    private Long id;
    private Serializable createTime;
    private FormData formData;
    private List<String> dataOptions;
    private FormField formField;
    private String tenantKey;

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Serializable getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(Serializable createTime) {
        this.createTime = createTime;
    }

    public FormData getFormData() {
        return this.formData;
    }

    public void setFormData(FormData formData) {
        this.formData = formData;
    }

    public List<String> getDataOptions() {
        return this.dataOptions;
    }

    public void setDataOptions(List<String> dataOptions) {
        this.dataOptions = dataOptions;
    }

    public FormField getFormField() {
        return this.formField;
    }

    public void setFormField(FormField formField) {
        this.formField = formField;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }
}

