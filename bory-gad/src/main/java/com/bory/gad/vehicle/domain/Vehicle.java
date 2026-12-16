package com.bory.gad.vehicle.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.gad.common.domain.StdEntity;

import java.math.BigDecimal;

/**
 * 车辆档案 gad_vehicle。
 *
 * <p>三条刻意的「不存」：
 * <ol>
 *   <li><b>不存 vehicleUsage / vehicleNature</b> —— 一律从 categoryId 继承。
 *       档案写「公务车」、分类写「厂内车」的双存，是同一事实两份真相。</li>
 *   <li><b>不存 nextMaintenanceKm / nextMaintenanceDate</b> —— 保养计划才有资格拥有
 *       「下次该做什么」，档案存的是计划的派生结果，改一次间隔就要全表回刷。</li>
 *   <li><b>不存 RESERVED / IN_USE / MAINTENANCE / INSPECTION / IDLE</b> —— 全部由
 *       未完成单据现算，见{@link #vehicleStatus}。</li>
 * </ol>
 */
@TableName("gad_vehicle")
public class Vehicle extends StdEntity {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("category_id")
    private Long categoryId;

    /**
     * 所属工厂 hr_org.id（org_type = 'FACTORY'）。
     *
     * <p>前 12 批 DDL 全部有这个字段，第 01 批原稿把它丢了 —— 多工厂企业
     * 无法回答「这台车属于哪个厂」。允许为空（来源 hr_org）。
     */
    @TableField("factory_org_id")
    private Long factoryOrgId;

    /** 归属部门 hr_org.id（org_type = 'DEPT'）。 */
    @TableField("dept_id")
    private Long deptId;

    /** 常驻地点 site.id（地点主档），允许为空。 */
    @TableField("location_id")
    private Long locationId;

    /** 固定资产台账 ams_asset.id —— 阻塞项 B4，资产模块是否存在尚未确认。 */
    @TableField("asset_id")
    private Long assetId;

    /** 车辆管理编码。与固定资产编号**独立**（VMS 继承第 3 条）。 */
    @TableField("vehicle_code")
    private String vehicleCode;

    @TableField("vehicle_name")
    private String vehicleName;

    /**
     * 车牌号。**可空**。
     *
     * <p>厂内车辆与叉车没有车牌。原稿把它改成 NOT NULL，等于要求给叉车编一个假牌照；
     * 而假牌照会和真牌照撞 uk_gad_vehicle_plate —— 要么插不进去，要么两家厂都用 "F-01"。
     * 唯一键允许 NULL 重复，正是为了让无牌车合法共存。
     */
    @TableField("plate_no")
    private String plateNo;

    @TableField("vin")
    private String vin;

    @TableField("engine_no")
    private String engineNo;

    @TableField("brand_name")
    private String brandName;

    @TableField("model_name")
    private String modelName;

    @TableField("fuel_type")
    private String fuelType;

    @TableField("seat_count")
    private Integer seatCount;

    @TableField("max_load_kg")
    private BigDecimal maxLoadKg;

    @TableField("color")
    private String color;

    @TableField("primary_driver_id")
    private Long primaryDriverId;

    /**
     * 里程快照缓存。**权威在 gad_vehicle_meter_record**。
     *
     * <p>这张表存的是「最后一次有效读数」的冗余，为的是列表页不必每次去 meter_record
     * 做 group by max。冗余列必须能追溯到来源，否则就是第 7 个互不相同的里程值
     * （原稿里 initial_mileage / meter_record / trip / check / energy / maintenance /
     * forklift 七处并存，没有一处有资格叫权威）。
     */
    @TableField("current_mileage_km")
    private BigDecimal currentMileageKm;

    @TableField("current_work_hours")
    private BigDecimal currentWorkHours;

    /** 产生上面两个缓存值的计量流水 ID，用于对账。 */
    @TableField("last_meter_record_id")
    private Long lastMeterRecordId;

    @TableField("etc_card_no")
    private String etcCardNo;

    @TableField("fuel_card_no")
    private String fuelCardNo;

    /**
     * 车辆主状态。只有 NORMAL / LOCKED / SCRAPPED 三值。
     *
     * <p>可用性（能不能现在派出去）由视图 v_gad_vehicle_availability 现算：
     * NORMAL 且无未完成派车、无进行中行程、无未完成维修、无进行中检查、
     * 且证照 / 保险 / 年检全部未过期。
     */
    @TableField("vehicle_status")
    private String vehicleStatus;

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

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public Long getFactoryOrgId() {
        return factoryOrgId;
    }

    public void setFactoryOrgId(Long factoryOrgId) {
        this.factoryOrgId = factoryOrgId;
    }

    public Long getDeptId() {
        return deptId;
    }

    public void setDeptId(Long deptId) {
        this.deptId = deptId;
    }

    public Long getLocationId() {
        return locationId;
    }

    public void setLocationId(Long locationId) {
        this.locationId = locationId;
    }

    public Long getAssetId() {
        return assetId;
    }

    public void setAssetId(Long assetId) {
        this.assetId = assetId;
    }

    public String getVehicleCode() {
        return vehicleCode;
    }

    public void setVehicleCode(String vehicleCode) {
        this.vehicleCode = vehicleCode;
    }

    public String getVehicleName() {
        return vehicleName;
    }

    public void setVehicleName(String vehicleName) {
        this.vehicleName = vehicleName;
    }

    public String getPlateNo() {
        return plateNo;
    }

    public void setPlateNo(String plateNo) {
        this.plateNo = plateNo;
    }

    public String getVin() {
        return vin;
    }

    public void setVin(String vin) {
        this.vin = vin;
    }

    public String getEngineNo() {
        return engineNo;
    }

    public void setEngineNo(String engineNo) {
        this.engineNo = engineNo;
    }

    public String getBrandName() {
        return brandName;
    }

    public void setBrandName(String brandName) {
        this.brandName = brandName;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public String getFuelType() {
        return fuelType;
    }

    public void setFuelType(String fuelType) {
        this.fuelType = fuelType;
    }

    public Integer getSeatCount() {
        return seatCount;
    }

    public void setSeatCount(Integer seatCount) {
        this.seatCount = seatCount;
    }

    public BigDecimal getMaxLoadKg() {
        return maxLoadKg;
    }

    public void setMaxLoadKg(BigDecimal maxLoadKg) {
        this.maxLoadKg = maxLoadKg;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public Long getPrimaryDriverId() {
        return primaryDriverId;
    }

    public void setPrimaryDriverId(Long primaryDriverId) {
        this.primaryDriverId = primaryDriverId;
    }

    public BigDecimal getCurrentMileageKm() {
        return currentMileageKm;
    }

    public void setCurrentMileageKm(BigDecimal currentMileageKm) {
        this.currentMileageKm = currentMileageKm;
    }

    public BigDecimal getCurrentWorkHours() {
        return currentWorkHours;
    }

    public void setCurrentWorkHours(BigDecimal currentWorkHours) {
        this.currentWorkHours = currentWorkHours;
    }

    public Long getLastMeterRecordId() {
        return lastMeterRecordId;
    }

    public void setLastMeterRecordId(Long lastMeterRecordId) {
        this.lastMeterRecordId = lastMeterRecordId;
    }

    public String getEtcCardNo() {
        return etcCardNo;
    }

    public void setEtcCardNo(String etcCardNo) {
        this.etcCardNo = etcCardNo;
    }

    public String getFuelCardNo() {
        return fuelCardNo;
    }

    public void setFuelCardNo(String fuelCardNo) {
        this.fuelCardNo = fuelCardNo;
    }

    public String getVehicleStatus() {
        return vehicleStatus;
    }

    public void setVehicleStatus(String vehicleStatus) {
        this.vehicleStatus = vehicleStatus;
    }
}
