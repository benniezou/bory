
package com.bory.weaver.pojo.eb.res.form.vo;

import java.io.Serializable;

public class DataDetail
implements Serializable {
    private Long fieldId;
    private String content;

    public Long getFieldId() {
        return this.fieldId;
    }

    public void setFieldId(Long fieldId) {
        this.fieldId = fieldId;
    }

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}

