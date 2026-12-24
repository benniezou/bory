
package com.bory.weaver.pojo.form.params.vo;

import java.io.Serializable;

public class ReportField
implements Serializable {
    private String fieldId;
    private String fieldValue;

    public ReportField() {
    }

    public ReportField(String fieldId, String fieldValue) {
        this.fieldId = fieldId;
        this.fieldValue = fieldValue;
    }

    public String getFieldId() {
        return this.fieldId;
    }

    public void setFieldId(String fieldId) {
        this.fieldId = fieldId;
    }

    public String getFieldValue() {
        return this.fieldValue;
    }

    public void setFieldValue(String fieldValue) {
        this.fieldValue = fieldValue;
    }
}

