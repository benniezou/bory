
package com.bory.weaver.pojo.flow.params;

import java.io.Serializable;
import java.util.List;

public class CreateRequestNew
implements Serializable {
    private String content;
    private String fieldId;
    private String type;
    private Integer dataIndex;
    private List<RequestDataOption> dataOptions;
    private String dataKey;
    private Long subFormId;

    public String getDataKey() {
        return this.dataKey;
    }

    public void setDataKey(String dataKey) {
        this.dataKey = dataKey;
    }

    public Long getSubFormId() {
        return this.subFormId;
    }

    public void setSubFormId(Long subFormId) {
        this.subFormId = subFormId;
    }

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getFieldId() {
        return this.fieldId;
    }

    public void setFieldId(String fieldId) {
        this.fieldId = fieldId;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Integer getDataIndex() {
        return this.dataIndex;
    }

    public void setDataIndex(Integer dataIndex) {
        this.dataIndex = dataIndex;
    }

    public List<RequestDataOption> getDataOptions() {
        return this.dataOptions;
    }

    public void setDataOptions(List<RequestDataOption> dataOptions) {
        this.dataOptions = dataOptions;
    }
}

