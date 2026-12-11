package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 文件安全扫描结果回写请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmFileScanResultDTO
{
    /** 扫描状态：CLEAN/INFECTED/ERROR/SKIPPED（字典 erp_pm_file_scan_status） */
    @NotBlank(message = "扫描状态不能为空")
    @Pattern(regexp = "\\s*(CLEAN|INFECTED|ERROR|SKIPPED)\\s*", message = "不支持的扫描状态")
    private String scanStatus;
    /** 备注（写回文件对象备注列） */
    private String remark;

    public String getScanStatus() { return scanStatus; }
    public void setScanStatus(String scanStatus) { this.scanStatus = scanStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
