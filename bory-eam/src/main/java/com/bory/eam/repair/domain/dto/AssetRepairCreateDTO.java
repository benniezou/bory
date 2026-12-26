package com.bory.eam.repair.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 手工报修入参
 *
 * @author bory
 * @date 2026-12-02
 */
public class AssetRepairCreateDTO
{
    /** 资产ID */
    @NotNull(message = "资产不能为空")
    private Long assetId;

    /** 故障描述 */
    @NotBlank(message = "故障描述不能为空")
    @Size(max = 500, message = "故障描述长度不能超过500个字符")
    private String faultDesc;

    /** 故障类型（字典 erp_eam_fault_type，可空） */
    @Size(max = 64, message = "故障类型长度不能超过64个字符")
    private String faultType;

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public String getFaultDesc() { return faultDesc; }
    public void setFaultDesc(String faultDesc) { this.faultDesc = faultDesc; }

    public String getFaultType() { return faultType; }
    public void setFaultType(String faultType) { this.faultType = faultType; }
}
