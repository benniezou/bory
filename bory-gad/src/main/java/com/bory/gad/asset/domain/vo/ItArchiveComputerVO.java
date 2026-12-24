package com.bory.gad.asset.domain.vo;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 电脑档案列表行（扩展行 + 主档摘要；摘要字段供详情抽屉面板使用）。
 *
 * @author bory
 * @date 2026-12-07
 */
public class ItArchiveComputerVO
{
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long assetId;

    /* ---------- 扩展字段 ---------- */
    private String deviceCode;
    private String hostname;
    private String computerType;
    private String cpuModel;
    private Integer cpuCores;
    private Integer cpuThreads;
    private Integer memoryGb;
    private Integer sysDiskGb;
    private String ipAddress;
    private String osVersion;
    private String diskEncryptionStatus;
    private String wiredMac;
    private String wirelessMac;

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

    public String getHostname() { return hostname; }
    public void setHostname(String hostname) { this.hostname = hostname; }

    public String getDeviceCode() { return deviceCode; }
    public void setDeviceCode(String deviceCode) { this.deviceCode = deviceCode; }

    public String getComputerType() { return computerType; }
    public void setComputerType(String computerType) { this.computerType = computerType; }

    public String getCpuModel() { return cpuModel; }
    public void setCpuModel(String cpuModel) { this.cpuModel = cpuModel; }

    public Integer getCpuCores() { return cpuCores; }
    public void setCpuCores(Integer cpuCores) { this.cpuCores = cpuCores; }

    public Integer getCpuThreads() { return cpuThreads; }
    public void setCpuThreads(Integer cpuThreads) { this.cpuThreads = cpuThreads; }

    public Integer getMemoryGb() { return memoryGb; }
    public void setMemoryGb(Integer memoryGb) { this.memoryGb = memoryGb; }

    public Integer getSysDiskGb() { return sysDiskGb; }
    public void setSysDiskGb(Integer sysDiskGb) { this.sysDiskGb = sysDiskGb; }

    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }

    public String getOsVersion() { return osVersion; }
    public void setOsVersion(String osVersion) { this.osVersion = osVersion; }

    public String getDiskEncryptionStatus() { return diskEncryptionStatus; }
    public void setDiskEncryptionStatus(String diskEncryptionStatus) { this.diskEncryptionStatus = diskEncryptionStatus; }

    public String getWiredMac() { return wiredMac; }
    public void setWiredMac(String wiredMac) { this.wiredMac = wiredMac; }

    public String getWirelessMac() { return wirelessMac; }
    public void setWirelessMac(String wirelessMac) { this.wirelessMac = wirelessMac; }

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
