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
import jakarta.validation.constraints.Pattern;
import java.time.LocalDateTime;

/**
 * IT信息设备扩展实体（关联 asset_info.id）
 */
@TableName("asset_it_info_device")
public class AssetItInfoDevice extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    @NotNull(message = "关联主资产 assetId 不能为空")
    private Long assetId;

    /** 设备编号（编码规则 IT_DEVICE 自动生成） */
    private String deviceCode;

    /** 统一设备身份ID（md_equipment.id；无身份登记时为空） */
    private Long equipmentId;

    @NotEmpty(message = "设备大类不能为空")
    @Pattern(regexp = "NETWORK|SECURITY|PERIPHERAL|AV|STORAGE|OTHER", message = "设备大类不合法")
    private String deviceCategory;

    private String deviceSubCategory;

    private String hardwareVersion;

    private String firmwareVersion;

    private String mgmtIp;

    private String vlanId;

    private String subnetMask;

    private String macAddress;

    private String uplinkPortInfo;

    private Long maintainerId;

    private String maintainerName;

    private String warrantyLevel;

    private String serviceContractNo;

    private String inspectionCycle;

    private LocalDateTime lastInspectionTime;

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

    public String getDeviceCategory() {
        return deviceCategory;
    }

    public void setDeviceCategory(String deviceCategory) {
        this.deviceCategory = deviceCategory;
    }

    public String getDeviceSubCategory() {
        return deviceSubCategory;
    }

    public void setDeviceSubCategory(String deviceSubCategory) {
        this.deviceSubCategory = deviceSubCategory;
    }

    public String getHardwareVersion() {
        return hardwareVersion;
    }

    public void setHardwareVersion(String hardwareVersion) {
        this.hardwareVersion = hardwareVersion;
    }

    public String getFirmwareVersion() {
        return firmwareVersion;
    }

    public void setFirmwareVersion(String firmwareVersion) {
        this.firmwareVersion = firmwareVersion;
    }

    public String getMgmtIp() {
        return mgmtIp;
    }

    public void setMgmtIp(String mgmtIp) {
        this.mgmtIp = mgmtIp;
    }

    public String getVlanId() {
        return vlanId;
    }

    public void setVlanId(String vlanId) {
        this.vlanId = vlanId;
    }

    public String getSubnetMask() {
        return subnetMask;
    }

    public void setSubnetMask(String subnetMask) {
        this.subnetMask = subnetMask;
    }

    public String getMacAddress() {
        return macAddress;
    }

    public void setMacAddress(String macAddress) {
        this.macAddress = macAddress;
    }

    public String getUplinkPortInfo() {
        return uplinkPortInfo;
    }

    public void setUplinkPortInfo(String uplinkPortInfo) {
        this.uplinkPortInfo = uplinkPortInfo;
    }

    public Long getMaintainerId() {
        return maintainerId;
    }

    public void setMaintainerId(Long maintainerId) {
        this.maintainerId = maintainerId;
    }

    public String getMaintainerName() {
        return maintainerName;
    }

    public void setMaintainerName(String maintainerName) {
        this.maintainerName = maintainerName;
    }

    public String getWarrantyLevel() {
        return warrantyLevel;
    }

    public void setWarrantyLevel(String warrantyLevel) {
        this.warrantyLevel = warrantyLevel;
    }

    public String getServiceContractNo() {
        return serviceContractNo;
    }

    public void setServiceContractNo(String serviceContractNo) {
        this.serviceContractNo = serviceContractNo;
    }

    public String getInspectionCycle() {
        return inspectionCycle;
    }

    public void setInspectionCycle(String inspectionCycle) {
        this.inspectionCycle = inspectionCycle;
    }

    public LocalDateTime getLastInspectionTime() {
        return lastInspectionTime;
    }

    public void setLastInspectionTime(LocalDateTime lastInspectionTime) {
        this.lastInspectionTime = lastInspectionTime;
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
