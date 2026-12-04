
package com.bory.weaver.pojo.form.params.vo;

import java.io.Serializable;
import java.util.List;

public class SubDetail
implements Serializable {
    private Integer dataIndex;
    private String fieldValue;
    private List<ReportField> fields;

    public SubDetail() {
    }

    public SubDetail(Integer dataIndex, String fieldValue) {
        this.dataIndex = dataIndex;
        this.fieldValue = fieldValue;
    }

    public Integer getDataIndex() {
        return this.dataIndex;
    }

    public void setDataIndex(Integer dataIndex) {
        this.dataIndex = dataIndex;
    }

    public String getFieldValue() {
        return this.fieldValue;
    }

    public void setFieldValue(String fieldValue) {
        this.fieldValue = fieldValue;
    }

    public List<ReportField> getFields() {
        return this.fields;
    }

    public void setFields(List<ReportField> fields) {
        this.fields = fields;
    }
}

