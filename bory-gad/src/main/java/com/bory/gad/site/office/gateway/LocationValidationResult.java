package com.bory.gad.site.office.gateway;

/**
 * 地点主档校验结果。
 *
 * <p>GAD 只消费「能不能用」和展示名，不复制 site 地点主档的任何主数据字段。
 */
public class LocationValidationResult {

    private boolean valid;

    private String message;

    private String locationName;

    private String fullPath;

    private String status;

    /** 所属领域（V2 固定五大领域），办公场所只允许关联 OFFICE 领域 */
    private String domainCode;

    /** 主要用途（用于上层做领域用途兼容校验） */
    private String primaryUsage;

    /** 物理类型 */
    private String locationType;

    public LocationValidationResult() {
    }

    public static LocationValidationResult invalid(String message) {
        LocationValidationResult result = new LocationValidationResult();
        result.setValid(false);
        result.setMessage(message);
        return result;
    }

    public boolean isValid() {
        return valid;
    }

    public void setValid(boolean valid) {
        this.valid = valid;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getLocationName() {
        return locationName;
    }

    public void setLocationName(String locationName) {
        this.locationName = locationName;
    }

    public String getFullPath() {
        return fullPath;
    }

    public void setFullPath(String fullPath) {
        this.fullPath = fullPath;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDomainCode() {
        return domainCode;
    }

    public void setDomainCode(String domainCode) {
        this.domainCode = domainCode;
    }

    public String getPrimaryUsage() {
        return primaryUsage;
    }

    public void setPrimaryUsage(String primaryUsage) {
        this.primaryUsage = primaryUsage;
    }

    public String getLocationType() {
        return locationType;
    }

    public void setLocationType(String locationType) {
        this.locationType = locationType;
    }
}
