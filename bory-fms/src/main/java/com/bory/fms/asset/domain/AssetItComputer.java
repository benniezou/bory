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

/**
 * IT电脑设备扩展实体（关联 asset_info.id）
 */
@TableName("asset_it_computer")
public class AssetItComputer extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    @NotNull(message = "关联主资产 assetId 不能为空")
    private Long assetId;

    /** 设备编号（编码规则 IT_DEVICE 自动生成） */
    private String deviceCode;

    /** 统一设备身份ID（md_equipment.id；无身份登记时为空） */
    private Long equipmentId;

    @NotEmpty(message = "主机名不能为空")
    private String hostname;

    private String domainStatus;

    private String computerType;

    private String chassisForm;

    @NotEmpty(message = "CPU型号不能为空")
    private String cpuModel;

    private Integer cpuCores;

    private Integer cpuThreads;

    private Integer memoryGb;

    private String memoryDetail;

    private String sysDiskType;

    private Integer sysDiskGb;

    private Integer dataDiskGb;

    private String gpuModel;

    private String motherboard;

    private String monitorAssetIds;

    private String wiredMac;

    private String wirelessMac;

    private String ipAddress;

    private String ipAssignMode;

    private String osVersion;

    private String osLicenseType;

    private String edrStatus;

    private String usbPolicy;

    private String diskEncryptionStatus;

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

    public String getHostname() {
        return hostname;
    }

    public void setHostname(String hostname) {
        this.hostname = hostname;
    }

    public String getDomainStatus() {
        return domainStatus;
    }

    public void setDomainStatus(String domainStatus) {
        this.domainStatus = domainStatus;
    }

    public String getComputerType() {
        return computerType;
    }

    public void setComputerType(String computerType) {
        this.computerType = computerType;
    }

    public String getChassisForm() {
        return chassisForm;
    }

    public void setChassisForm(String chassisForm) {
        this.chassisForm = chassisForm;
    }

    public String getCpuModel() {
        return cpuModel;
    }

    public void setCpuModel(String cpuModel) {
        this.cpuModel = cpuModel;
    }

    public Integer getCpuCores() {
        return cpuCores;
    }

    public void setCpuCores(Integer cpuCores) {
        this.cpuCores = cpuCores;
    }

    public Integer getCpuThreads() {
        return cpuThreads;
    }

    public void setCpuThreads(Integer cpuThreads) {
        this.cpuThreads = cpuThreads;
    }

    public Integer getMemoryGb() {
        return memoryGb;
    }

    public void setMemoryGb(Integer memoryGb) {
        this.memoryGb = memoryGb;
    }

    public String getMemoryDetail() {
        return memoryDetail;
    }

    public void setMemoryDetail(String memoryDetail) {
        this.memoryDetail = memoryDetail;
    }

    public String getSysDiskType() {
        return sysDiskType;
    }

    public void setSysDiskType(String sysDiskType) {
        this.sysDiskType = sysDiskType;
    }

    public Integer getSysDiskGb() {
        return sysDiskGb;
    }

    public void setSysDiskGb(Integer sysDiskGb) {
        this.sysDiskGb = sysDiskGb;
    }

    public Integer getDataDiskGb() {
        return dataDiskGb;
    }

    public void setDataDiskGb(Integer dataDiskGb) {
        this.dataDiskGb = dataDiskGb;
    }

    public String getGpuModel() {
        return gpuModel;
    }

    public void setGpuModel(String gpuModel) {
        this.gpuModel = gpuModel;
    }

    public String getMotherboard() {
        return motherboard;
    }

    public void setMotherboard(String motherboard) {
        this.motherboard = motherboard;
    }

    public String getMonitorAssetIds() {
        return monitorAssetIds;
    }

    public void setMonitorAssetIds(String monitorAssetIds) {
        this.monitorAssetIds = monitorAssetIds;
    }

    public String getWiredMac() {
        return wiredMac;
    }

    public void setWiredMac(String wiredMac) {
        this.wiredMac = wiredMac;
    }

    public String getWirelessMac() {
        return wirelessMac;
    }

    public void setWirelessMac(String wirelessMac) {
        this.wirelessMac = wirelessMac;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

    public String getIpAssignMode() {
        return ipAssignMode;
    }

    public void setIpAssignMode(String ipAssignMode) {
        this.ipAssignMode = ipAssignMode;
    }

    public String getOsVersion() {
        return osVersion;
    }

    public void setOsVersion(String osVersion) {
        this.osVersion = osVersion;
    }

    public String getOsLicenseType() {
        return osLicenseType;
    }

    public void setOsLicenseType(String osLicenseType) {
        this.osLicenseType = osLicenseType;
    }

    public String getEdrStatus() {
        return edrStatus;
    }

    public void setEdrStatus(String edrStatus) {
        this.edrStatus = edrStatus;
    }

    public String getUsbPolicy() {
        return usbPolicy;
    }

    public void setUsbPolicy(String usbPolicy) {
        this.usbPolicy = usbPolicy;
    }

    public String getDiskEncryptionStatus() {
        return diskEncryptionStatus;
    }

    public void setDiskEncryptionStatus(String diskEncryptionStatus) {
        this.diskEncryptionStatus = diskEncryptionStatus;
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
