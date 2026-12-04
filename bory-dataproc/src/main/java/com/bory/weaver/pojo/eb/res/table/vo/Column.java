
package com.bory.weaver.pojo.eb.res.table.vo;

import java.io.Serializable;
import java.util.List;

public class Column
implements Serializable {
    private String title;
    private String dataIndex;
    private String width;
    private boolean isCustomTitle;
    private String align;
    private String textAlign;
    private boolean hide;
    private boolean newLine;
    private boolean compile;
    private boolean isPrimaryKey;
    private boolean mustShow;
    private String fieldId;
    private String componentKey;
    private List<String> children;
    private Integer rowSpan;
    private String listFieldId;
    private boolean hasFieldAction;
    private boolean associated;
    private boolean detailColumn;
    private boolean customTitle;
    private boolean primaryKey;

    public String getTitle() {
        return this.title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDataIndex() {
        return this.dataIndex;
    }

    public void setDataIndex(String dataIndex) {
        this.dataIndex = dataIndex;
    }

    public String getWidth() {
        return this.width;
    }

    public void setWidth(String width) {
        this.width = width;
    }

    public boolean isCustomTitle() {
        return this.isCustomTitle;
    }

    public void setCustomTitle(boolean customTitle) {
        this.isCustomTitle = customTitle;
    }

    public String getAlign() {
        return this.align;
    }

    public void setAlign(String align) {
        this.align = align;
    }

    public String getTextAlign() {
        return this.textAlign;
    }

    public void setTextAlign(String textAlign) {
        this.textAlign = textAlign;
    }

    public boolean isHide() {
        return this.hide;
    }

    public void setHide(boolean hide) {
        this.hide = hide;
    }

    public boolean isNewLine() {
        return this.newLine;
    }

    public void setNewLine(boolean newLine) {
        this.newLine = newLine;
    }

    public boolean isCompile() {
        return this.compile;
    }

    public void setCompile(boolean compile) {
        this.compile = compile;
    }

    public boolean isPrimaryKey() {
        return this.isPrimaryKey;
    }

    public void setPrimaryKey(boolean primaryKey) {
        this.isPrimaryKey = primaryKey;
    }

    public boolean isMustShow() {
        return this.mustShow;
    }

    public void setMustShow(boolean mustShow) {
        this.mustShow = mustShow;
    }

    public String getFieldId() {
        return this.fieldId;
    }

    public void setFieldId(String fieldId) {
        this.fieldId = fieldId;
    }

    public String getComponentKey() {
        return this.componentKey;
    }

    public void setComponentKey(String componentKey) {
        this.componentKey = componentKey;
    }

    public List<String> getChildren() {
        return this.children;
    }

    public void setChildren(List<String> children) {
        this.children = children;
    }

    public Integer getRowSpan() {
        return this.rowSpan;
    }

    public void setRowSpan(Integer rowSpan) {
        this.rowSpan = rowSpan;
    }

    public String getListFieldId() {
        return this.listFieldId;
    }

    public void setListFieldId(String listFieldId) {
        this.listFieldId = listFieldId;
    }

    public boolean isHasFieldAction() {
        return this.hasFieldAction;
    }

    public void setHasFieldAction(boolean hasFieldAction) {
        this.hasFieldAction = hasFieldAction;
    }

    public boolean isAssociated() {
        return this.associated;
    }

    public void setAssociated(boolean associated) {
        this.associated = associated;
    }

    public boolean isDetailColumn() {
        return this.detailColumn;
    }

    public void setDetailColumn(boolean detailColumn) {
        this.detailColumn = detailColumn;
    }
}

