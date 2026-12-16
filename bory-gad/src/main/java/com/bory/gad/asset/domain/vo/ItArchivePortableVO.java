package com.bory.gad.asset.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 便携设备档案列表行（扩展行 + 主档摘要；摘要字段供详情抽屉面板使用）。
 *
 * @author bory
 * @date 2026-12-07
 */
public class ItArchivePortableVO
{
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long assetId;

    /* ---------- 扩展字段 ---------- */
    private String deviceCode;
    private String deviceType;
    private String imei1;
    private String imei2;
    private String cpuModel;
    private Integer memoryGb;
    private Integer storageGb;
    private BigDecimal screenInch;
    private String wifiMac;
    private String simCardNo;
    private String usageMode;
    private LocalDate expectedReturnDate;
    private String mdmStatus;
    private String encryptionStatus;
    private Integer remoteWipeTested;
    private String accessoriesInfo;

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

    public String getDeviceType() { return deviceType; }
    public void setDeviceType(String deviceType) { this.deviceType = deviceType; }

    public String getDeviceCode() { return deviceCode; }
    public void setDeviceCode(String deviceCode) { this.deviceCode = deviceCode; }

    public String getImei1() { return imei1; }
    public void setImei1(String imei1) { this.imei1 = imei1; }

    public String getImei2() { return imei2; }
    public void setImei2(String imei2) { this.imei2 = imei2; }

    public String getCpuModel() { return cpuModel; }
    public void setCpuModel(String cpuModel) { this.cpuModel = cpuModel; }

    public Integer getMemoryGb() { return memoryGb; }
    public void setMemoryGb(Integer memoryGb) { this.memoryGb = memoryGb; }

    public Integer getStorageGb() { return storageGb; }
    public void setStorageGb(Integer storageGb) { this.storageGb = storageGb; }

    public BigDecimal getScreenInch() { return screenInch; }
    public void setScreenInch(BigDecimal screenInch) { this.screenInch = screenInch; }

    public String getWifiMac() { return wifiMac; }
    public void setWifiMac(String wifiMac) { this.wifiMac = wifiMac; }

    public String getSimCardNo() { return simCardNo; }
    public void setSimCardNo(String simCardNo) { this.simCardNo = simCardNo; }

    public String getUsageMode() { return usageMode; }
    public void setUsageMode(String usageMode) { this.usageMode = usageMode; }

    public LocalDate getExpectedReturnDate() { return expectedReturnDate; }
    public void setExpectedReturnDate(LocalDate expectedReturnDate) { this.expectedReturnDate = expectedReturnDate; }

    public String getMdmStatus() { return mdmStatus; }
    public void setMdmStatus(String mdmStatus) { this.mdmStatus = mdmStatus; }

    public String getEncryptionStatus() { return encryptionStatus; }
    public void setEncryptionStatus(String encryptionStatus) { this.encryptionStatus = encryptionStatus; }

    public Integer getRemoteWipeTested() { return remoteWipeTested; }
    public void setRemoteWipeTested(Integer remoteWipeTested) { this.remoteWipeTested = remoteWipeTested; }

    public String getAccessoriesInfo() { return accessoriesInfo; }
    public void setAccessoriesInfo(String accessoriesInfo) { this.accessoriesInfo = accessoriesInfo; }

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
