package com.bory.gad.vendor.dto;

/**
 * 分类新建请求（GAD-BE-04.4.8.9 的输入，本阶段只定义契约不接服务）。
 *
 * <p>ID 用 Long 而不是 String：请求侧传数字，响应侧才按「API 中 BIGINT 用字符串」输出。
 * 反过来会让 Controller 到处 parse，非法输入变成 500 而不是 400。
 *
 * <p>没有 jakarta.validation 注解：仓库无 pom，校验器在不在 classpath 无法确认，
 * 校验一律在服务层显式抛 ServiceException。
 */
public class VendorCategoryCreateRequest {

    /** 公司级必填，集团级必须为空。 */
    private Long companyId;

    private String categoryCode;

    private String categoryName;

    /** 父分类 ID，根节点为空。 */
    private Long parentId;

    /** GROUP / COMPANY；不传时按 companyId 推导。 */
    private String scopeType;

    private Integer sortOrder;

    private String description;

    public VendorCategoryCreateRequest() {
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public String getCategoryCode() {
        return categoryCode;
    }

    public void setCategoryCode(String categoryCode) {
        this.categoryCode = categoryCode;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public Long getParentId() {
        return parentId;
    }

    public void setParentId(Long parentId) {
        this.parentId = parentId;
    }

    public String getScopeType() {
        return scopeType;
    }

    public void setScopeType(String scopeType) {
        this.scopeType = scopeType;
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
}
