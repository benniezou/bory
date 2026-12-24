
package com.bory.weaver.pojo.eb.res.table.vo;

import java.io.Serializable;
import java.util.List;

public class CommonFilter
implements Serializable {
    private String id;
    private String tenantKey;
    private String listId;
    private String fieldId;
    private String fieldName;
    private String fieldType;
    private Integer showOrder;
    private String showName;
    private String componentKey;
    private String isQuick;
    private String isAdvance;
    private Integer required;
    private boolean multiSelect;
    private String objId;
    private Integer deleteType;
    private Integer optionEnable;
    private Integer defaultType;
    private String showPosition;
    private List<String> tileOptionList;
    private ListFilterDefaultSet listFilterDefaultSets;
    private FieldConfig fieldConfig;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public String getListId() {
        return this.listId;
    }

    public void setListId(String listId) {
        this.listId = listId;
    }

    public String getFieldId() {
        return this.fieldId;
    }

    public void setFieldId(String fieldId) {
        this.fieldId = fieldId;
    }

    public String getFieldName() {
        return this.fieldName;
    }

    public void setFieldName(String fieldName) {
        this.fieldName = fieldName;
    }

    public String getFieldType() {
        return this.fieldType;
    }

    public void setFieldType(String fieldType) {
        this.fieldType = fieldType;
    }

    public Integer getShowOrder() {
        return this.showOrder;
    }

    public void setShowOrder(Integer showOrder) {
        this.showOrder = showOrder;
    }

    public String getShowName() {
        return this.showName;
    }

    public void setShowName(String showName) {
        this.showName = showName;
    }

    public String getComponentKey() {
        return this.componentKey;
    }

    public void setComponentKey(String componentKey) {
        this.componentKey = componentKey;
    }

    public String getIsQuick() {
        return this.isQuick;
    }

    public void setIsQuick(String isQuick) {
        this.isQuick = isQuick;
    }

    public String getIsAdvance() {
        return this.isAdvance;
    }

    public void setIsAdvance(String isAdvance) {
        this.isAdvance = isAdvance;
    }

    public Integer getRequired() {
        return this.required;
    }

    public void setRequired(Integer required) {
        this.required = required;
    }

    public boolean isMultiSelect() {
        return this.multiSelect;
    }

    public void setMultiSelect(boolean multiSelect) {
        this.multiSelect = multiSelect;
    }

    public String getObjId() {
        return this.objId;
    }

    public void setObjId(String objId) {
        this.objId = objId;
    }

    public Integer getDeleteType() {
        return this.deleteType;
    }

    public void setDeleteType(Integer deleteType) {
        this.deleteType = deleteType;
    }

    public Integer getOptionEnable() {
        return this.optionEnable;
    }

    public void setOptionEnable(Integer optionEnable) {
        this.optionEnable = optionEnable;
    }

    public Integer getDefaultType() {
        return this.defaultType;
    }

    public void setDefaultType(Integer defaultType) {
        this.defaultType = defaultType;
    }

    public String getShowPosition() {
        return this.showPosition;
    }

    public void setShowPosition(String showPosition) {
        this.showPosition = showPosition;
    }

    public List<String> getTileOptionList() {
        return this.tileOptionList;
    }

    public void setTileOptionList(List<String> tileOptionList) {
        this.tileOptionList = tileOptionList;
    }

    public ListFilterDefaultSet getListFilterDefaultSets() {
        return this.listFilterDefaultSets;
    }

    public void setListFilterDefaultSets(ListFilterDefaultSet listFilterDefaultSets) {
        this.listFilterDefaultSets = listFilterDefaultSets;
    }

    public FieldConfig getFieldConfig() {
        return this.fieldConfig;
    }

    public void setFieldConfig(FieldConfig fieldConfig) {
        this.fieldConfig = fieldConfig;
    }
}

