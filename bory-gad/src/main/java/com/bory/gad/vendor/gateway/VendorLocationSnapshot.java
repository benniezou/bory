package com.bory.gad.vendor.gateway;

/**
 * 地点主档快照（服务区域用）。
 *
 * <p>DDL 的 location_name_snapshot 是 NOT NULL，因此新建/修改服务区域时必须拿到名称；
 * 拿不到就不允许落库，不能用「地点 #123」这类占位字符串冒充快照。
 */
public class VendorLocationSnapshot {

    private Long locationId;

    private String locationCode;

    private String locationName;

    private String locationPath;

    private boolean active;

    public VendorLocationSnapshot() {
    }

    public Long getLocationId() {
        return locationId;
    }

    public void setLocationId(Long locationId) {
        this.locationId = locationId;
    }

    public String getLocationCode() {
        return locationCode;
    }

    public void setLocationCode(String locationCode) {
        this.locationCode = locationCode;
    }

    public String getLocationName() {
        return locationName;
    }

    public void setLocationName(String locationName) {
        this.locationName = locationName;
    }

    public String getLocationPath() {
        return locationPath;
    }

    public void setLocationPath(String locationPath) {
        this.locationPath = locationPath;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
