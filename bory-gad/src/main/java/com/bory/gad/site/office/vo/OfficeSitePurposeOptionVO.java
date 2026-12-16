package com.bory.gad.site.office.vo;

/**
 * 办公场所用途下拉项，形状与前端 SelectOption 对齐。
 */
public class OfficeSitePurposeOptionVO {

    private String id;

    private String label;

    private String code;

    private boolean disabled;

    public OfficeSitePurposeOptionVO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public boolean isDisabled() {
        return disabled;
    }

    public void setDisabled(boolean disabled) {
        this.disabled = disabled;
    }
}
