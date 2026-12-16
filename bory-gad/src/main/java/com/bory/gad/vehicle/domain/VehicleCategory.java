package com.bory.gad.vehicle.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.gad.common.domain.StdEntity;

import java.math.BigDecimal;

/**
 * 车辆分类 gad_vehicle_category。
 *
 * <p>用途（vehicleUsage）与性质（vehicleNature）是两个**正交**维度，不可合并：
 * <ul>
 *   <li>性质回答「这是什么车」—— 载客 / 载货 / 专项作业 / 厂内设备</li>
 *   <li>用途回答「这车干什么用」—— 公务 / 物流 / 厂内 / 叉车 / 其他</li>
 * </ul>
 * GAD-08.06 公务用车、08.09 物流任务、08.10 厂内任务三条流程完全靠用途区分。
 * 原稿把它们合并成 vehicle_kind 一列，还把 NEW_ENERGY 塞进去，结果用途信息整体丢失。
 */
@TableName("gad_vehicle_category")
public class VehicleCategory extends StdEntity {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    /** 顶级为 0，不用 NULL —— NULL 进了唯一键会互相逃逸。 */
    @TableField("parent_id")
    private Long parentId;

    @TableField("category_code")
    private String categoryCode;

    @TableField("category_name")
    private String categoryName;

    @TableField("vehicle_nature")
    private String vehicleNature;

    @TableField("vehicle_usage")
    private String vehicleUsage;

    /** 1 是 / 0 否。厂内无人搬运设备为 0。 */
    @TableField("require_driver")
    private Integer requireDriver;

    /** 1 是 / 0 否。与 trackWorkHours 至少一个为 1（DDL CHECK ck_gad_vehicle_category_track）。 */
    @TableField("track_mileage")
    private Integer trackMileage;

    @TableField("track_work_hours")
    private Integer trackWorkHours;

    @TableField("require_daily_check")
    private Integer requireDailyCheck;

    /** NULL 表示不按里程保养。 */
    @TableField("default_maintenance_km")
    private BigDecimal defaultMaintenanceKm;

    /** NULL 表示不按时间保养。 */
    @TableField("default_maintenance_days")
    private Integer defaultMaintenanceDays;

    @TableField("sort_order")
    private Integer sortOrder;

    @TableField("status")
    private String status;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public Long getParentId() {
        return parentId;
    }

    public void setParentId(Long parentId) {
        this.parentId = parentId;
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

    public String getVehicleNature() {
        return vehicleNature;
    }

    public void setVehicleNature(String vehicleNature) {
        this.vehicleNature = vehicleNature;
    }

    public String getVehicleUsage() {
        return vehicleUsage;
    }

    public void setVehicleUsage(String vehicleUsage) {
        this.vehicleUsage = vehicleUsage;
    }

    public Integer getRequireDriver() {
        return requireDriver;
    }

    public void setRequireDriver(Integer requireDriver) {
        this.requireDriver = requireDriver;
    }

    public Integer getTrackMileage() {
        return trackMileage;
    }

    public void setTrackMileage(Integer trackMileage) {
        this.trackMileage = trackMileage;
    }

    public Integer getTrackWorkHours() {
        return trackWorkHours;
    }

    public void setTrackWorkHours(Integer trackWorkHours) {
        this.trackWorkHours = trackWorkHours;
    }

    public Integer getRequireDailyCheck() {
        return requireDailyCheck;
    }

    public void setRequireDailyCheck(Integer requireDailyCheck) {
        this.requireDailyCheck = requireDailyCheck;
    }

    public BigDecimal getDefaultMaintenanceKm() {
        return defaultMaintenanceKm;
    }

    public void setDefaultMaintenanceKm(BigDecimal defaultMaintenanceKm) {
        this.defaultMaintenanceKm = defaultMaintenanceKm;
    }

    public Integer getDefaultMaintenanceDays() {
        return defaultMaintenanceDays;
    }

    public void setDefaultMaintenanceDays(Integer defaultMaintenanceDays) {
        this.defaultMaintenanceDays = defaultMaintenanceDays;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
