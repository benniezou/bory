package com.bory.asset.domain.dto;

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

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public String getFaultDesc() { return faultDesc; }
    public void setFaultDesc(String faultDesc) { this.faultDesc = faultDesc; }
}
