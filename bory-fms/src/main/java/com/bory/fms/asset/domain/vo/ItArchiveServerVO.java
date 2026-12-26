package com.bory.fms.asset.domain.vo;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 服务器档案列表行（扩展行 + 主档摘要；摘要字段供详情抽屉面板使用）。
 *
 * @author bory
 * @date 2026-12-07
 */
public class ItArchiveServerVO
{
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long assetId;

    /* ---------- 档案主体身份 ---------- */
    private String deviceCode;
    private String serverCode;
    private String serverName;
    private String serverType;

    /* ---------- 扩展字段 ---------- */
    private String hostname;
    private String cabinetNo;
    private Integer startU;
    private Integer endU;
    private Integer rackUnits;
    private String formFactor;
    private String envType;
    private String criticalityLevel;
    private String businessSystem;
    private String saOwnerName;
    private String businessIp;
    private String osHypervisor;
    private String runStatus;

    /* ---------- 主档摘要 ---------- */
    private String assetCode;
    private String assetName;
    private String assetStatus;
    private String brand;
    private String specModel;
    private String serialNo;
    private String deptName;
    private String custodianName;
    private String siteName;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public String getServerCode() { return serverCode; }
    public void setServerCode(String serverCode) { this.serverCode = serverCode; }

    public String getDeviceCode() { return deviceCode; }
    public void setDeviceCode(String deviceCode) { this.deviceCode = deviceCode; }

    public String getServerName() { return serverName; }
    public void setServerName(String serverName) { this.serverName = serverName; }

    public String getServerType() { return serverType; }
    public void setServerType(String serverType) { this.serverType = serverType; }

    public String getHostname() { return hostname; }
    public void setHostname(String hostname) { this.hostname = hostname; }

    public String getCabinetNo() { return cabinetNo; }
    public void setCabinetNo(String cabinetNo) { this.cabinetNo = cabinetNo; }

    public Integer getStartU() { return startU; }
    public void setStartU(Integer startU) { this.startU = startU; }

    public Integer getEndU() { return endU; }
    public void setEndU(Integer endU) { this.endU = endU; }

    public Integer getRackUnits() { return rackUnits; }
    public void setRackUnits(Integer rackUnits) { this.rackUnits = rackUnits; }

    public String getFormFactor() { return formFactor; }
    public void setFormFactor(String formFactor) { this.formFactor = formFactor; }

    public String getEnvType() { return envType; }
    public void setEnvType(String envType) { this.envType = envType; }

    public String getCriticalityLevel() { return criticalityLevel; }
    public void setCriticalityLevel(String criticalityLevel) { this.criticalityLevel = criticalityLevel; }

    public String getBusinessSystem() { return businessSystem; }
    public void setBusinessSystem(String businessSystem) { this.businessSystem = businessSystem; }

    public String getSaOwnerName() { return saOwnerName; }
    public void setSaOwnerName(String saOwnerName) { this.saOwnerName = saOwnerName; }

    public String getBusinessIp() { return businessIp; }
    public void setBusinessIp(String businessIp) { this.businessIp = businessIp; }

    public String getOsHypervisor() { return osHypervisor; }
    public void setOsHypervisor(String osHypervisor) { this.osHypervisor = osHypervisor; }

    public String getRunStatus() { return runStatus; }
    public void setRunStatus(String runStatus) { this.runStatus = runStatus; }

    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }

    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }

    public String getAssetStatus() { return assetStatus; }
    public void setAssetStatus(String assetStatus) { this.assetStatus = assetStatus; }

    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public String getSerialNo() { return serialNo; }
    public void setSerialNo(String serialNo) { this.serialNo = serialNo; }

    public String getDeptName() { return deptName; }
    public void setDeptName(String deptName) { this.deptName = deptName; }

    public String getCustodianName() { return custodianName; }
    public void setCustodianName(String custodianName) { this.custodianName = custodianName; }

    public String getSiteName() { return siteName; }
    public void setSiteName(String siteName) { this.siteName = siteName; }
}
