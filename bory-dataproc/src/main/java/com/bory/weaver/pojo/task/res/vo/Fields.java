
package com.bory.weaver.pojo.task.res.vo;

import java.io.Serializable;
import java.util.List;

public class Fields
implements Serializable {
    private String title;
    private String fieldId;
    private String order;
    private String componentKey;
    private List<Options> options;
    private String describe;

    public String getTitle() {
        return this.title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getFieldId() {
        return this.fieldId;
    }

    public void setFieldId(String fieldId) {
        this.fieldId = fieldId;
    }

    public String getOrder() {
        return this.order;
    }

    public void setOrder(String order) {
        this.order = order;
    }

    public String getComponentKey() {
        return this.componentKey;
    }

    public void setComponentKey(String componentKey) {
        this.componentKey = componentKey;
    }

    public List<Options> getOptions() {
        return this.options;
    }

    public void setOptions(List<Options> options) {
        this.options = options;
    }

    public String getDescribe() {
        return this.describe;
    }

    public void setDescribe(String describe) {
        this.describe = describe;
    }
}

