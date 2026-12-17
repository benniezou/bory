package com.bory.gad.vehicle.archive.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 车辆日常安全检查记录实体（gad_vehicle_check_record）。
 * <p>检查记录仅创建与一次复核确认（confirmed_by 为空时可确认）。</p>
 */
@TableName("gad_vehicle_check_record")
public class VehicleCheckRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("site_id")
    private Long siteId;

    @TableField("vehicle_id")
    private Long vehicleId;

    @TableField("check_no")
    private String checkNo;

    @TableField("check_type")
    private String checkType;

    @TableField("check_at")
    private LocalDateTime checkAt;

    @TableField("checker_id")
    private Long checkerId;

    @TableField("checker_name")
    private String checkerName;

    @TableField("mileage_reading")
    private BigDecimal mileageReading;

    @TableField("operating_hours")
    private BigDecimal operatingHours;

    @TableField("check_result")
    private String checkResult;

    @TableField("defect_count")
    private Integer defectCount;

    @TableField("vehicle_restricted")
    private Integer vehicleRestricted;

    @TableField("remark")
    private String remark;

    @TableField("confirmed_by")
    private Long confirmedBy;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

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

    public Long getSiteId() {
        return siteId;
    }

    public void setSiteId(Long siteId) {
        this.siteId = siteId;
    }

    public Long getVehicleId() {
        return vehicleId;
    }

    public void setVehicleId(Long vehicleId) {
        this.vehicleId = vehicleId;
    }

    public String getCheckNo() {
        return checkNo;
    }

    public void setCheckNo(String checkNo) {
        this.checkNo = checkNo;
    }

    public String getCheckType() {
        return checkType;
    }

    public void setCheckType(String checkType) {
        this.checkType = checkType;
    }

    public LocalDateTime getCheckAt() {
        return checkAt;
    }

    public void setCheckAt(LocalDateTime checkAt) {
        this.checkAt = checkAt;
    }

    public Long getCheckerId() {
        return checkerId;
    }

    public void setCheckerId(Long checkerId) {
        this.checkerId = checkerId;
    }

    public String getCheckerName() {
        return checkerName;
    }

    public void setCheckerName(String checkerName) {
        this.checkerName = checkerName;
    }

    public BigDecimal getMileageReading() {
        return mileageReading;
    }

    public void setMileageReading(BigDecimal mileageReading) {
        this.mileageReading = mileageReading;
    }

    public BigDecimal getOperatingHours() {
        return operatingHours;
    }

    public void setOperatingHours(BigDecimal operatingHours) {
        this.operatingHours = operatingHours;
    }

    public String getCheckResult() {
        return checkResult;
    }

    public void setCheckResult(String checkResult) {
        this.checkResult = checkResult;
    }

    public Integer getDefectCount() {
        return defectCount;
    }

    public void setDefectCount(Integer defectCount) {
        this.defectCount = defectCount;
    }

    public Integer getVehicleRestricted() {
        return vehicleRestricted;
    }

    public void setVehicleRestricted(Integer vehicleRestricted) {
        this.vehicleRestricted = vehicleRestricted;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public Long getConfirmedBy() {
        return confirmedBy;
    }

    public void setConfirmedBy(Long confirmedBy) {
        this.confirmedBy = confirmedBy;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }

    public void setConfirmedAt(LocalDateTime confirmedAt) {
        this.confirmedAt = confirmedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
