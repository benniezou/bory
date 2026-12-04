
package com.bory.weaver.pojo.form.params.vo;

import java.io.Serializable;
import java.util.List;

public class ReportDetail
implements Serializable {
    private String fieldId;
    private String fieldValue;
    private String complexId;
    private List<ReportField> fields;
    private List<SubDetail> subDetail;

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

    public String getComplexId() {
        return this.complexId;
    }

    public void setComplexId(String complexId) {
        this.complexId = complexId;
    }

    public List<ReportField> getFields() {
        return this.fields;
    }

    public void setFields(List<ReportField> fields) {
        this.fields = fields;
    }

    public List<SubDetail> getSubDetail() {
        return this.subDetail;
    }

    public void setSubDetail(List<SubDetail> subDetail) {
        this.subDetail = subDetail;
    }
}

