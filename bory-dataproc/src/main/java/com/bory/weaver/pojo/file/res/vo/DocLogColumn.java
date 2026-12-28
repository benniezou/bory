
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;

public class DocLogColumn
implements Serializable {
    private String title;
    private String dataIndex;
    private String width;
    private String orderKey;
    private boolean isCustomTitle;
    private String align;
    private String textAlign;
    private boolean hide;
    private boolean newLine;
    private boolean compile;
    private boolean isPrimaryKey;
    private boolean mustShow;
    private boolean isLocaleDate;
    private boolean retainTimeFormat;
    private boolean primaryKey;
    private boolean customTitle;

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

    public String getOrderKey() {
        return this.orderKey;
    }

    public void setOrderKey(String orderKey) {
        this.orderKey = orderKey;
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

    public boolean isLocaleDate() {
        return this.isLocaleDate;
    }

    public void setLocaleDate(boolean localeDate) {
        this.isLocaleDate = localeDate;
    }

    public boolean isRetainTimeFormat() {
        return this.retainTimeFormat;
    }

    public void setRetainTimeFormat(boolean retainTimeFormat) {
        this.retainTimeFormat = retainTimeFormat;
    }
}

