
package com.bory.weaver.pojo.form.res.vo;

import java.io.Serializable;

public class FormField
implements Serializable {
    private String componentKey;
    private boolean delete;
    private Long id;
    private boolean required;
    private String title;
    private SubForm subForm;
    private Integer showOrder;
    private String dataKey;

    public Integer getShowOrder() {
        return this.showOrder;
    }

    public void setShowOrder(Integer showOrder) {
        this.showOrder = showOrder;
    }

    public String getDataKey() {
        return this.dataKey;
    }

    public void setDataKey(String dataKey) {
        this.dataKey = dataKey;
    }

    public String getComponentKey() {
        return this.componentKey;
    }

    public void setComponentKey(String componentKey) {
        this.componentKey = componentKey;
    }

    public boolean isDelete() {
        return this.delete;
    }

    public void setDelete(boolean delete) {
        this.delete = delete;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public boolean isRequired() {
        return this.required;
    }

    public void setRequired(boolean required) {
        this.required = required;
    }

    public String getTitle() {
        return this.title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public SubForm getSubForm() {
        return this.subForm;
    }

    public void setSubForm(SubForm subForm) {
        this.subForm = subForm;
    }
}

