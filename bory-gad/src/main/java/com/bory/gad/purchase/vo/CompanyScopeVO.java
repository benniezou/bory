package com.bory.gad.purchase.vo;

import java.util.List;

/**
 * 当前登录人的行政域公司范围（前端页面取 companyId 的唯一来源）。
 *
 * <p>库里没有公司主数据表，因此只回 ID 不回名称；前端显示沿用「公司 + ID」口径。
 */
public class CompanyScopeVO {

    private List<String> companyIds;

    private String defaultCompanyId;

    /** true 表示平台数据权限网关放行全部公司（当前无网关，一般为 false）。 */
    private boolean allCompanies;

    public List<String> getCompanyIds() {
        return companyIds;
    }

    public void setCompanyIds(List<String> companyIds) {
        this.companyIds = companyIds;
    }

    public String getDefaultCompanyId() {
        return defaultCompanyId;
    }

    public void setDefaultCompanyId(String defaultCompanyId) {
        this.defaultCompanyId = defaultCompanyId;
    }

    public boolean isAllCompanies() {
        return allCompanies;
    }

    public void setAllCompanies(boolean allCompanies) {
        this.allCompanies = allCompanies;
    }
}
