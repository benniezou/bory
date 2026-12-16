package com.bory.gad.asset.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import java.time.LocalDate;

@TableName("asset_server_info")
public class AssetServerInfo extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("factory_id")
    private Long factoryId;

    @TableField("plant_code")
    private String plantCode;

    @TableField("asset_id")
    private Long assetId;

    /** 设备编号（编码规则 IT_DEVICE 自动生成） */
    @TableField("device_code")
    private String deviceCode;

    /** 统一设备身份ID（md_equipment.id；无身份登记时为空） */
    @TableField("equipment_id")
    private Long equipmentId;

    @TableField("server_code")
    private String serverCode;

    @TableField("server_name")
    private String serverName;

    @TableField("server_type")
    private String serverType;

    /** 宿主机服务器ID（server_type=VM 时指向物理宿主 asset_server_info.id） */
    @TableField("host_server_id")
    private Long hostServerId;

    @TableField("manufacturer")
    private String manufacturer;

    @TableField("server_model")
    private String serverModel;

    @TableField("cpu_model")
    private String cpuModel;

    @TableField("cpu_cores")
    private Integer cpuCores;

    @TableField("memory_size")
    private String memorySize;

    @TableField("disk_config")
    private String diskConfig;

    @TableField("operating_system")
    private String operatingSystem;

    @TableField("ip_address")
    private String ipAddress;

    @TableField("management_ip")
    private String managementIp;

    @TableField("hostname")
    private String hostname;

    @TableField("rack_location")
    private String rackLocation;

    @TableField("server_purpose")
    private String serverPurpose;

    @TableField("service_status")
    private String serviceStatus;

    @TableField("online_date")
    private LocalDate onlineDate;

    @TableField("warranty_end_date")
    private LocalDate warrantyEndDate;

    @TableLogic(value = "0", delval = "1")
    @TableField("is_deleted")
    private Integer isDeleted;

    @Version
    @TableField("version")
    private Integer version;

    @TableField(value = "update_by_name", fill = FieldFill.INSERT_UPDATE)
    private String updateByName;

    // ---- 以下为吸收自 asset_it_server 的专业配置列（09_it_equipment_link.sql） ----

    @TableField("form_factor")
    private String formFactor;

    @TableField("rack_units")
    private Integer rackUnits;

    @TableField("chassis_no")
    private String chassisNo;

    @TableField("cabinet_asset_id")
    private Long cabinetAssetId;

    @TableField("cabinet_no")
    private String cabinetNo;

    @TableField("start_u")
    private Integer startU;

    @TableField("end_u")
    private Integer endU;

    @TableField("business_system")
    private String businessSystem;

    @TableField("env_type")
    private String envType;

    @TableField("criticality_level")
    private String criticalityLevel;

    @TableField("sa_owner_id")
    private Long saOwnerId;

    @TableField("sa_owner_name")
    private String saOwnerName;

    @TableField("app_owner_id")
    private Long appOwnerId;

    @TableField("app_owner_name")
    private String appOwnerName;

    @TableField("backup_owner_name")
    private String backupOwnerName;

    @TableField("cpu_sockets")
    private Integer cpuSockets;

    @TableField("cpu_total_cores")
    private Integer cpuTotalCores;

    @TableField("memory_gb")
    private Integer memoryGb;

    @TableField("memory_detail")
    private String memoryDetail;

    @TableField("storage_raid_config")
    private String storageRaidConfig;

    @TableField("network_config")
    private String networkConfig;

    @TableField("power_config")
    private String powerConfig;

    @TableField("business_ip")
    private String businessIp;

    @TableField("oob_mgmt_ip")
    private String oobMgmtIp;

    @TableField("oob_mgmt_url")
    private String oobMgmtUrl;

    @TableField("os_hypervisor")
    private String osHypervisor;

    @TableField("monitor_agent_status")
    private String monitorAgentStatus;

    @TableField("warranty_level")
    private String warrantyLevel;

    @TableField("key_spare_parts")
    private String keySpareParts;

    @TableField("run_status")
    private String runStatus;

    public String getUpdateByName() {
        return updateByName;
    }

    public void setUpdateByName(String updateByName) {
        this.updateByName = updateByName;
    }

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

    public Long getFactoryId() {
        return factoryId;
    }

    public void setFactoryId(Long factoryId) {
        this.factoryId = factoryId;
    }

    public String getPlantCode() {
        return plantCode;
    }

    public void setPlantCode(String plantCode) {
        this.plantCode = plantCode;
    }

    public Long getAssetId() {
        return assetId;
    }

    public void setAssetId(Long assetId) {
        this.assetId = assetId;
    }

    public String getServerCode() {
        return serverCode;
    }

    public void setServerCode(String serverCode) {
        this.serverCode = serverCode;
    }

    public String getServerName() {
        return serverName;
    }

    public void setServerName(String serverName) {
        this.serverName = serverName;
    }

    public String getServerType() {
        return serverType;
    }

    public void setServerType(String serverType) {
        this.serverType = serverType;
    }

    public String getManufacturer() {
        return manufacturer;
    }

    public void setManufacturer(String manufacturer) {
        this.manufacturer = manufacturer;
    }

    public String getServerModel() {
        return serverModel;
    }

    public void setServerModel(String serverModel) {
        this.serverModel = serverModel;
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

    public String getMemorySize() {
        return memorySize;
    }

    public void setMemorySize(String memorySize) {
        this.memorySize = memorySize;
    }

    public String getDiskConfig() {
        return diskConfig;
    }

    public void setDiskConfig(String diskConfig) {
        this.diskConfig = diskConfig;
    }

    public String getOperatingSystem() {
        return operatingSystem;
    }

    public void setOperatingSystem(String operatingSystem) {
        this.operatingSystem = operatingSystem;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

    public String getManagementIp() {
        return managementIp;
    }

    public void setManagementIp(String managementIp) {
        this.managementIp = managementIp;
    }

    public String getHostname() {
        return hostname;
    }

    public void setHostname(String hostname) {
        this.hostname = hostname;
    }

    public String getRackLocation() {
        return rackLocation;
    }

    public void setRackLocation(String rackLocation) {
        this.rackLocation = rackLocation;
    }

    public String getServerPurpose() {
        return serverPurpose;
    }

    public void setServerPurpose(String serverPurpose) {
        this.serverPurpose = serverPurpose;
    }

    public String getServiceStatus() {
        return serviceStatus;
    }

    public void setServiceStatus(String serviceStatus) {
        this.serviceStatus = serviceStatus;
    }

    public LocalDate getOnlineDate() {
        return onlineDate;
    }

    public void setOnlineDate(LocalDate onlineDate) {
        this.onlineDate = onlineDate;
    }

    public LocalDate getWarrantyEndDate() {
        return warrantyEndDate;
    }

    public void setWarrantyEndDate(LocalDate warrantyEndDate) {
        this.warrantyEndDate = warrantyEndDate;
    }

    public Integer getIsDeleted() {
        return isDeleted;
    }

    public void setIsDeleted(Integer isDeleted) {
        this.isDeleted = isDeleted;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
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

    public Long getHostServerId() {
        return hostServerId;
    }

    public void setHostServerId(Long hostServerId) {
        this.hostServerId = hostServerId;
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
}
