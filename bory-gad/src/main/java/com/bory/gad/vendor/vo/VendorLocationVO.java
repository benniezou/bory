package com.bory.gad.vendor.vo;

/**
 * 服务区域行 VO（详情用）。
 *
 * <p>与只给 ID 列表相比，多返回快照里的编码/名称/路径：
 * 地点被停用或改名后，详情仍要能显示「建档时是哪个地点」。
 */
public class VendorLocationVO {

    private String id;

    private String locationId;

    private String locationCode;

    private String locationName;

    private String locationPath;

    /** 是否主要服务地点。 */
    private Boolean primary;

    private Integer sortOrder;

    public VendorLocationVO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getLocationId() {
        return locationId;
    }

    public void setLocationId(String locationId) {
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

    public Boolean getPrimary() {
        return primary;
    }

    public void setPrimary(Boolean primary) {
        this.primary = primary;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }
}
