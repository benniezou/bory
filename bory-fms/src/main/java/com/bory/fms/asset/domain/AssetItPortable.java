package com.bory.fms.asset.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * IT便携设备扩展实体（关联 asset_info.id）
 */
@TableName("asset_it_portable")
public class AssetItPortable extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    @NotNull(message = "关联主资产 assetId 不能为空")
    private Long assetId;

    /** 设备编号（编码规则 IT_DEVICE 自动生成） */
    private String deviceCode;

    /** 统一设备身份ID（md_equipment.id；无身份登记时为空） */
    private Long equipmentId;

    @NotEmpty(message = "便携类型不能为空")
    private String deviceType;

    private String imei1;

    private String imei2;

    private String cpuModel;

    private Integer memoryGb;

    private Integer storageGb;

    private BigDecimal screenInch;

    private String wifiMac;

    /** 有线 MAC（便携设备如有有线网口） */
    private String wiredMac;

    private String simCardNo;

    private String usageMode;

    private LocalDate expectedReturnDate;

    private String mdmStatus;

    private String encryptionStatus;

    private Integer remoteWipeTested;

    private String accessoriesInfo;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getAssetId() {
        return assetId;
    }

    public void setAssetId(Long assetId) {
        this.assetId = assetId;
    }

    public String getDeviceCode() {
        return deviceCode;
    }

    public void setDeviceCode(String deviceCode) {
        this.deviceCode = deviceCode;
    }

    public Long getEquipmentId() {
        return equipmentId;
    }

    public void setEquipmentId(Long equipmentId) {
        this.equipmentId = equipmentId;
    }

    public String getDeviceType() {
        return deviceType;
    }

    public void setDeviceType(String deviceType) {
        this.deviceType = deviceType;
    }

    public String getImei1() {
        return imei1;
    }

    public void setImei1(String imei1) {
        this.imei1 = imei1;
    }

    public String getImei2() {
        return imei2;
    }

    public void setImei2(String imei2) {
        this.imei2 = imei2;
    }

    public String getCpuModel() {
        return cpuModel;
    }

    public void setCpuModel(String cpuModel) {
        this.cpuModel = cpuModel;
    }

    public Integer getMemoryGb() {
        return memoryGb;
    }

    public void setMemoryGb(Integer memoryGb) {
        this.memoryGb = memoryGb;
    }

    public Integer getStorageGb() {
        return storageGb;
    }

    public void setStorageGb(Integer storageGb) {
        this.storageGb = storageGb;
    }

    public BigDecimal getScreenInch() {
        return screenInch;
    }

    public void setScreenInch(BigDecimal screenInch) {
        this.screenInch = screenInch;
    }

    public String getWifiMac() {
        return wifiMac;
    }

    public void setWifiMac(String wifiMac) {
        this.wifiMac = wifiMac;
    }

    public String getWiredMac() {
        return wiredMac;
    }

    public void setWiredMac(String wiredMac) {
        this.wiredMac = wiredMac;
    }

    public String getSimCardNo() {
        return simCardNo;
    }

    public void setSimCardNo(String simCardNo) {
        this.simCardNo = simCardNo;
    }

    public String getUsageMode() {
        return usageMode;
    }

    public void setUsageMode(String usageMode) {
        this.usageMode = usageMode;
    }

    public LocalDate getExpectedReturnDate() {
        return expectedReturnDate;
    }

    public void setExpectedReturnDate(LocalDate expectedReturnDate) {
        this.expectedReturnDate = expectedReturnDate;
    }

    public String getMdmStatus() {
        return mdmStatus;
    }

    public void setMdmStatus(String mdmStatus) {
        this.mdmStatus = mdmStatus;
    }

    public String getEncryptionStatus() {
        return encryptionStatus;
    }

    public void setEncryptionStatus(String encryptionStatus) {
        this.encryptionStatus = encryptionStatus;
    }

    public Integer getRemoteWipeTested() {
        return remoteWipeTested;
    }

    public void setRemoteWipeTested(Integer remoteWipeTested) {
        this.remoteWipeTested = remoteWipeTested;
    }

    public String getAccessoriesInfo() {
        return accessoriesInfo;
    }

    public void setAccessoriesInfo(String accessoriesInfo) {
        this.accessoriesInfo = accessoriesInfo;
    }

    /** 更新者姓名快照（审计冗余列） */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateByName;

    /** 删除标志（0代表存在，2代表删除） */
    @TableLogic
    private String delFlag;

    public String getUpdateByName()
    {
        return updateByName;
    }

    public void setUpdateByName(String updateByName)
    {
        this.updateByName = updateByName;
    }

    public String getDelFlag()
    {
        return delFlag;
    }

    public void setDelFlag(String delFlag)
    {
        this.delFlag = delFlag;
    }
}
