package com.bory.eam.mold.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 所有权变更入参（design §5.5：受保护操作，必须留原因）
 * <p>
 * 离开 COMPANY 时后端强制清空 asset_id；非 COMPANY 时所有方类型与所有方必填。
 * ownerPartyId 为雪花ID，前端按字符串传输，Jackson 自动转 Long。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public class MoldOwnershipDTO
{
    /** 所有权：COMPANY/CUSTOMER/SUPPLIER/LEASED（字典 erp_mold_ownership） */
    @NotBlank(message = "所有权不能为空")
    @Size(max = 20, message = "所有权长度不能超过20个字符")
    private String ownershipType;

    /** 所有方类型：SUPPLIER/CUSTOMER */
    @Size(max = 20, message = "所有方类型长度不能超过20个字符")
    private String ownerPartyType;

    /** 所有方ID（客户/供应商主档，雪花ID） */
    private Long ownerPartyId;

    /** 所有方名称快照 */
    @Size(max = 150, message = "所有方名称长度不能超过150个字符")
    private String ownerPartyName;

    /** 固定资产ID（仅 COMPANY 允许非空） */
    private Long assetId;

    /** 变更原因（写状态日志，change_reason 为 varchar(500)） */
    @NotBlank(message = "变更原因不能为空")
    @Size(max = 200, message = "变更原因长度不能超过200个字符")
    private String changeReason;

    public String getOwnershipType() { return ownershipType; }
    public void setOwnershipType(String ownershipType) { this.ownershipType = ownershipType; }

    public String getOwnerPartyType() { return ownerPartyType; }
    public void setOwnerPartyType(String ownerPartyType) { this.ownerPartyType = ownerPartyType; }

    public Long getOwnerPartyId() { return ownerPartyId; }
    public void setOwnerPartyId(Long ownerPartyId) { this.ownerPartyId = ownerPartyId; }

    public String getOwnerPartyName() { return ownerPartyName; }
    public void setOwnerPartyName(String ownerPartyName) { this.ownerPartyName = ownerPartyName; }

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
