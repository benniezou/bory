
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;
import java.util.List;

public class WorkFlowRequestDataDetail
implements Serializable {
    private String id;
    private WorkFlowRequestFromData formData;
    private FormField formField;
    private String content;
    private Long createTime;
    private List<String> dataOptions;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public WorkFlowRequestFromData getFormData() {
        return this.formData;
    }

    public void setFormData(WorkFlowRequestFromData formData) {
        this.formData = formData;
    }

    public FormField getFormField() {
        return this.formField;
    }

    public void setFormField(FormField formField) {
        this.formField = formField;
    }

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Long getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(Long createTime) {
        this.createTime = createTime;
    }

    public List<String> getDataOptions() {
        return this.dataOptions;
    }

    public void setDataOptions(List<String> dataOptions) {
        this.dataOptions = dataOptions;
    }
}

