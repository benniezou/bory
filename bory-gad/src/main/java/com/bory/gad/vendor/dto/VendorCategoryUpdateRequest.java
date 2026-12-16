package com.bory.gad.vendor.dto;

/**
 * 分类修改请求。
 *
 * <p>**编码与归属不可修改**：`category_code` 参与唯一键，`company_id` 决定可见性，
 * 二者一改就是「另一个分类」；要换归属应当新建 + 迁移引用，而不是原地改。
 * 移动（父子关系）走独立的 move 动作，不和普通字段编辑混在一个接口里——
 * 混在一起的后果是一次「改名字」不小心把整棵子树搬走。
 */
public class VendorCategoryUpdateRequest {

    private Long id;

    private Integer version;

    private String categoryName;

    private Integer sortOrder;

    private String description;

    /** 操作原因，写入历史（可空，但建议必填以便回溯）。 */
    private String reason;

    public VendorCategoryUpdateRequest() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
