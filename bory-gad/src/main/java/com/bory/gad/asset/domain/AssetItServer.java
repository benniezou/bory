package com.bory.gad.asset.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.bory.common.core.domain.BaseEntity;

/**
 * IT服务器设备扩展实体（关联 asset_info.id）
 */
@TableName("asset_it_server")
public class AssetItServer extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long assetId;

    /** 统一设备身份ID（md_equipment.id；无身份登记时为空） */
    private Long equipmentId;

    private String hostname;

    private String formFactor;

    private Integer rackUnits;

    private String chassisNo;

    private Long cabinetAssetId;

    private String cabinetNo;

    private Integer startU;

    private Integer endU;

    private String businessSystem;

    private String envType;

    private String criticalityLevel;

    private Long saOwnerId;

    private String saOwnerName;

    private Long appOwnerId;

    private String appOwnerName;

    private String backupOwnerName;

    private String cpuModel;

    private Integer cpuSockets;

    private Integer cpuTotalCores;

    private Integer memoryGb;

    private String memoryDetail;

    private String storageRaidConfig;

    private String networkConfig;

    private String powerConfig;

    private String businessIp;

    private String oobMgmtIp;

    private String oobMgmtUrl;

    private String osHypervisor;

    private String monitorAgentStatus;

    private String warrantyLevel;

    private String keySpareParts;

    private String runStatus;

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

    public String getFormFactor() {
        return formFactor;
    }

    public void setFormFactor(String formFactor) {
        this.formFactor = formFactor;
    }

    public Integer getRackUnits() {
        return rackUnits;
    }

    public void setRackUnits(Integer rackUnits) {
        this.rackUnits = rackUnits;
    }

    public String getChassisNo() {
        return chassisNo;
    }

    public void setChassisNo(String chassisNo) {
        this.chassisNo = chassisNo;
    }

    public Long getCabinetAssetId() {
        return cabinetAssetId;
    }

    public void setCabinetAssetId(Long cabinetAssetId) {
        this.cabinetAssetId = cabinetAssetId;
    }

    public String getCabinetNo() {
        return cabinetNo;
    }

    public void setCabinetNo(String cabinetNo) {
        this.cabinetNo = cabinetNo;
    }

    public Integer getStartU() {
        return startU;
    }

    public void setStartU(Integer startU) {
        this.startU = startU;
    }

    public Integer getEndU() {
        return endU;
    }

    public void setEndU(Integer endU) {
        this.endU = endU;
    }

    public String getBusinessSystem() {
        return businessSystem;
    }

    public void setBusinessSystem(String businessSystem) {
        this.businessSystem = businessSystem;
    }

    public String getEnvType() {
        return envType;
    }

    public void setEnvType(String envType) {
        this.envType = envType;
    }

    public String getCriticalityLevel() {
        return criticalityLevel;
    }

    public void setCriticalityLevel(String criticalityLevel) {
        this.criticalityLevel = criticalityLevel;
    }

    public Long getSaOwnerId() {
        return saOwnerId;
    }

    public void setSaOwnerId(Long saOwnerId) {
        this.saOwnerId = saOwnerId;
    }

    public String getSaOwnerName() {
        return saOwnerName;
    }

    public void setSaOwnerName(String saOwnerName) {
        this.saOwnerName = saOwnerName;
    }

    public Long getAppOwnerId() {
        return appOwnerId;
    }

    public void setAppOwnerId(Long appOwnerId) {
        this.appOwnerId = appOwnerId;
    }

    public String getAppOwnerName() {
        return appOwnerName;
    }

    public void setAppOwnerName(String appOwnerName) {
        this.appOwnerName = appOwnerName;
    }

    public String getBackupOwnerName() {
        return backupOwnerName;
    }

    public void setBackupOwnerName(String backupOwnerName) {
        this.backupOwnerName = backupOwnerName;
    }

    public String getCpuModel() {
        return cpuModel;
    }

    public void setCpuModel(String cpuModel) {
        this.cpuModel = cpuModel;
    }

    public Integer getCpuSockets() {
        return cpuSockets;
    }

    public void setCpuSockets(Integer cpuSockets) {
        this.cpuSockets = cpuSockets;
    }

    public Integer getCpuTotalCores() {
        return cpuTotalCores;
    }

    public void setCpuTotalCores(Integer cpuTotalCores) {
        this.cpuTotalCores = cpuTotalCores;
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

    public String getStorageRaidConfig() {
        return storageRaidConfig;
    }

    public void setStorageRaidConfig(String storageRaidConfig) {
        this.storageRaidConfig = storageRaidConfig;
    }

    public String getNetworkConfig() {
        return networkConfig;
    }

    public void setNetworkConfig(String networkConfig) {
        this.networkConfig = networkConfig;
    }

    public String getPowerConfig() {
        return powerConfig;
    }

    public void setPowerConfig(String powerConfig) {
        this.powerConfig = powerConfig;
    }

    public String getBusinessIp() {
        return businessIp;
    }

    public void setBusinessIp(String businessIp) {
        this.businessIp = businessIp;
    }

    public String getOobMgmtIp() {
        return oobMgmtIp;
    }

    public void setOobMgmtIp(String oobMgmtIp) {
        this.oobMgmtIp = oobMgmtIp;
    }

    public String getOobMgmtUrl() {
        return oobMgmtUrl;
    }

    public void setOobMgmtUrl(String oobMgmtUrl) {
        this.oobMgmtUrl = oobMgmtUrl;
    }

    public String getOsHypervisor() {
        return osHypervisor;
    }

    public void setOsHypervisor(String osHypervisor) {
        this.osHypervisor = osHypervisor;
    }

    public String getMonitorAgentStatus() {
        return monitorAgentStatus;
    }

    public void setMonitorAgentStatus(String monitorAgentStatus) {
        this.monitorAgentStatus = monitorAgentStatus;
    }

    public String getWarrantyLevel() {
        return warrantyLevel;
    }

    public void setWarrantyLevel(String warrantyLevel) {
        this.warrantyLevel = warrantyLevel;
    }

    public String getKeySpareParts() {
        return keySpareParts;
    }

    public void setKeySpareParts(String keySpareParts) {
        this.keySpareParts = keySpareParts;
    }

    public String getRunStatus() {
        return runStatus;
    }

    public void setRunStatus(String runStatus) {
        this.runStatus = runStatus;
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
