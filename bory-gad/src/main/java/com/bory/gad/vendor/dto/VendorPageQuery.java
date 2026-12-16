package com.bory.gad.vendor.dto;

/**
 * 服务商列表分页查询条件。
 *
 * <p><b>companyId 必须由 Controller 显式传</b>，不从 token 猜公司：
 * 当前 SecurityUtils 只确认到 getUserId()，没有核实是否有「当前登录用户公司范围」接口，
 * 猜公司会把数据权限写错。数据权限收窄在 Service 里做，收窄前先按传入 companyId 等值过滤。
 *
 * <p>字段类型与办公场所一致：pageNum/pageSize 用 long 并给默认值，
 * 避免前端不传时出现 0 页。
 */
public class VendorPageQuery {

    private Long companyId;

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

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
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
