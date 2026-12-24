package com.bory.gad.vendor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 服务区域关联 gad_service_provider_location。
 *
 * <p><b>primary_guard 是 STORED 生成列，不映射</b>（is_primary=1 时为 1，否则 NULL），
 * 配合唯一索引 uk_gad_sp_location_primary 保证「每个服务商最多一个主要地点」。
 *
 * <p>本表没有 del_flag：关联行删除即物理删除，历史价值由 gad_service_provider_history 承担。
 */
@TableName("gad_service_provider_location")
public class VendorLocation implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("service_provider_id")
    private Long vendorId;

    @TableField("location_id")
    private Long locationId;

    @TableField("location_code_snapshot")
    private String locationCodeSnapshot;

    /** NOT NULL：地点名称必须由地点主档服务解析出来，不能用占位串。 */
    @TableField("location_name_snapshot")
    private String locationNameSnapshot;

    @TableField("location_path_snapshot")
    private String locationPathSnapshot;

    /** 1 主要服务地点 / 0 普通。 */
    @TableField("is_primary")
    private Integer isPrimary;

    @TableField("sort_order")
    private Integer sortOrder;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public VendorLocation() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getVendorId() {
        return vendorId;
    }

    public void setVendorId(Long vendorId) {
        this.vendorId = vendorId;
    }

    public Long getLocationId() {
        return locationId;
    }

    public void setLocationId(Long locationId) {
        this.locationId = locationId;
    }

    public String getLocationCodeSnapshot() {
        return locationCodeSnapshot;
    }

    public void setLocationCodeSnapshot(String locationCodeSnapshot) {
        this.locationCodeSnapshot = locationCodeSnapshot;
    }

    public String getLocationNameSnapshot() {
        return locationNameSnapshot;
    }

    public void setLocationNameSnapshot(String locationNameSnapshot) {
        this.locationNameSnapshot = locationNameSnapshot;
    }

    public String getLocationPathSnapshot() {
        return locationPathSnapshot;
    }

    public void setLocationPathSnapshot(String locationPathSnapshot) {
        this.locationPathSnapshot = locationPathSnapshot;
    }

    public Integer getIsPrimary() {
        return isPrimary;
    }

    public void setIsPrimary(Integer isPrimary) {
        this.isPrimary = isPrimary;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
