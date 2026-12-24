package com.bory.gad.vendor.dto;

/**
 * 服务商列表分页查询条件。
 *
 * <p>数据范围与筛选条件由服务端统一处理。
 *
 * <p>pageNum/pageSize 用 long 并给默认值，避免前端不传时出现 0 页。
 */
public class VendorPageQuery {


    /** 编号精确/前缀匹配，由 Service 决定用 eq 还是 like（当前按 like 处理）。 */
    private String providerNo;

    /** 名称模糊匹配。 */
    private String providerName;

    private Long supplierId;

    private Long categoryId;

    private String status;

    private long pageNum = 1;

    private long pageSize = 20;

    public VendorPageQuery() {
    }



    public String getProviderNo() {
        return providerNo;
    }

    public void setProviderNo(String providerNo) {
        this.providerNo = providerNo;
    }

    public String getProviderName() {
        return providerName;
    }

    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }

    public Long getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(Long supplierId) {
        this.supplierId = supplierId;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public long getPageNum() {
        return pageNum;
    }

    public void setPageNum(long pageNum) {
        this.pageNum = pageNum;
    }

    public long getPageSize() {
        return pageSize;
    }

    public void setPageSize(long pageSize) {
        this.pageSize = pageSize;
    }
}
