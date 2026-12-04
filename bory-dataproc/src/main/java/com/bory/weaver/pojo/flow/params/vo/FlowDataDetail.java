
package com.bory.weaver.pojo.flow.params.vo;

import java.io.Serializable;

public class FlowDataDetail
implements Serializable {
    private String content;
    private String dataKey;
    private Long fieldId;
    private Long dataIndex;

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getDataKey() {
        return this.dataKey;
    }

    public void setDataKey(String dataKey) {
        this.dataKey = dataKey;
    }

    public Long getFieldId() {
        return this.fieldId;
    }

    public void setFieldId(Long fieldId) {
        this.fieldId = fieldId;
    }

    public Long getDataIndex() {
        return this.dataIndex;
    }

    public void setDataIndex(Long dataIndex) {
        this.dataIndex = dataIndex;
    }
}

