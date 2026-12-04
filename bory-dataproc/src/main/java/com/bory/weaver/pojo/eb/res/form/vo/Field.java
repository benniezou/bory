
package com.bory.weaver.pojo.eb.res.form.vo;

import java.io.Serializable;

public class Field
implements Serializable {
    private String fieldName;
    private String tenant_key;
    private String fieldKey;
    private String subFormIndex;
    private String TENANT_KEY;
    private String subFormId;
    private Long objId;
    private String fieldType;
    private String subFormName;
    private String fieldId;
    private String multiSelect;

    public String getFieldName() {
        return this.fieldName;
    }

    public void setFieldName(String fieldName) {
        this.fieldName = fieldName;
    }

    public String getTenant_key() {
        return this.tenant_key;
    }

    public void setTenant_key(String tenant_key) {
        this.tenant_key = tenant_key;
    }

    public String getFieldKey() {
        return this.fieldKey;
    }

    public void setFieldKey(String fieldKey) {
        this.fieldKey = fieldKey;
    }

    public String getSubFormIndex() {
        return this.subFormIndex;
    }

    public void setSubFormIndex(String subFormIndex) {
        this.subFormIndex = subFormIndex;
    }

    public String getTENANT_KEY() {
        return this.TENANT_KEY;
    }

    public void setTENANT_KEY(String TENANT_KEY) {
        this.TENANT_KEY = TENANT_KEY;
    }

    public String getSubFormId() {
        return this.subFormId;
    }

    public void setSubFormId(String subFormId) {
        this.subFormId = subFormId;
    }

    public Long getObjId() {
        return this.objId;
    }

    public void setObjId(Long objId) {
        this.objId = objId;
    }

    public String getFieldType() {
        return this.fieldType;
    }

    public void setFieldType(String fieldType) {
        this.fieldType = fieldType;
    }

    public String getSubFormName() {
        return this.subFormName;
    }

    public void setSubFormName(String subFormName) {
        this.subFormName = subFormName;
    }

    public String getFieldId() {
        return this.fieldId;
    }

    public void setFieldId(String fieldId) {
        this.fieldId = fieldId;
    }

    public String getMultiSelect() {
        return this.multiSelect;
    }

    public void setMultiSelect(String multiSelect) {
        this.multiSelect = multiSelect;
    }
}

