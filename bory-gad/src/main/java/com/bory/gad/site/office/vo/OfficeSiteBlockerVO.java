package com.bory.gad.site.office.vo;

/**
 * 办公场所暂停/关闭阻止事项。
 *
 * <p>businessNo / businessId 必须返回：前端要能据此跳转处理，不能只说「有未完成业务」。
 */
public class OfficeSiteBlockerVO {

    private String code;

    private String description;

    private Integer count;

    private String businessType;

    private String businessNo;

    private String businessId;

    public OfficeSiteBlockerVO() {
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Integer getCount() {
        return count;
    }

    public void setCount(Integer count) {
        this.count = count;
    }

    public String getBusinessType() {
        return businessType;
    }

    public void setBusinessType(String businessType) {
        this.businessType = businessType;
    }

    public String getBusinessNo() {
        return businessNo;
    }

    public void setBusinessNo(String businessNo) {
        this.businessNo = businessNo;
    }

    public String getBusinessId() {
        return businessId;
    }

    public void setBusinessId(String businessId) {
        this.businessId = businessId;
    }
}
