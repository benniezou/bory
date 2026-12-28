
package com.bory.weaver.pojo.form.params.vo;

import java.io.Serializable;
import java.util.List;

public class DataMapDetail
implements Serializable {
    private String fieldId;
    private List<String> fieldValue;

    public DataMapDetail() {
    }

    public DataMapDetail(String fieldId, List<String> fieldValue) {
        this.fieldId = fieldId;
        this.fieldValue = fieldValue;
    }

    public String getFieldId() {
        return this.fieldId;
    }

    public void setFieldId(String fieldId) {
        this.fieldId = fieldId;
    }

    public List<String> getFieldValue() {
        return this.fieldValue;
    }

    public void setFieldValue(List<String> fieldValue) {
        this.fieldValue = fieldValue;
    }
}

