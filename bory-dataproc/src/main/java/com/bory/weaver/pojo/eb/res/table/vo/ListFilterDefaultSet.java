
package com.bory.weaver.pojo.eb.res.table.vo;

import java.io.Serializable;
import java.util.List;

public class ListFilterDefaultSet
implements Serializable {
    private String listFilterId;
    private String optionEnable;
    private String defaultType;
    private String startValue;
    private String startValueSpan;
    private String endValue;
    private List<String> listFilterSets;
    private boolean multiSelect;
    private List<String> listGroupSets;
    private FieldInfo fieldInfo;

    public String getListFilterId() {
        return this.listFilterId;
    }

    public void setListFilterId(String listFilterId) {
        this.listFilterId = listFilterId;
    }

    public String getOptionEnable() {
        return this.optionEnable;
    }

    public void setOptionEnable(String optionEnable) {
        this.optionEnable = optionEnable;
    }

    public String getDefaultType() {
        return this.defaultType;
    }

    public void setDefaultType(String defaultType) {
        this.defaultType = defaultType;
    }

    public String getStartValue() {
        return this.startValue;
    }

    public void setStartValue(String startValue) {
        this.startValue = startValue;
    }

    public String getStartValueSpan() {
        return this.startValueSpan;
    }

    public void setStartValueSpan(String startValueSpan) {
        this.startValueSpan = startValueSpan;
    }

    public String getEndValue() {
        return this.endValue;
    }

    public void setEndValue(String endValue) {
        this.endValue = endValue;
    }

    public List<String> getListFilterSets() {
        return this.listFilterSets;
    }

    public void setListFilterSets(List<String> listFilterSets) {
        this.listFilterSets = listFilterSets;
    }

    public boolean isMultiSelect() {
        return this.multiSelect;
    }

    public void setMultiSelect(boolean multiSelect) {
        this.multiSelect = multiSelect;
    }

    public List<String> getListGroupSets() {
        return this.listGroupSets;
    }

    public void setListGroupSets(List<String> listGroupSets) {
        this.listGroupSets = listGroupSets;
    }

    public FieldInfo getFieldInfo() {
        return this.fieldInfo;
    }

    public void setFieldInfo(FieldInfo fieldInfo) {
        this.fieldInfo = fieldInfo;
    }
}

