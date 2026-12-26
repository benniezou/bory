package com.bory.fms.asset.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 资产变更调拨入参
 * <p>
 * 变更前快照不以此处的 before 字段为准：服务端在锁定资产后从数据库读取当前值，
 * 防止前端篡改历史。`beforeDeptId` 仅作为表单回显占位保留。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class AssetChangeDTO
{
    /** 资产ID */
    @NotNull(message = "资产不能为空")
    private Long assetId;

    /** 变更类型：ALLOCATE/TRANSFER/RETURN/STATUS_CHANGE（字典 erp_asset_change_type） */
    @NotBlank(message = "变更类型不能为空")
    @Size(max = 32, message = "变更类型长度不能超过32")
    private String changeType;

    /** 变更前部门ID（前端回显用，服务端不采信） */
    private Long beforeDeptId;

    /** 变更后部门ID（领用/调拨） */
    private Long afterDeptId;

    /** 变更后保管人ID（领用必填；调拨不允许变更） */
    private Long afterCustodianId;

    /** 变更后存放地点ID（site.id；领用/调拨/退库可指定） */
    private Long afterSiteId;

    /** 状态变更目标：仅 IDLE / IN_USE（STATUS_CHANGE 用） */
    @Size(max = 32, message = "目标状态长度不能超过32")
    private String afterStatus;

    /** 变更原因 */
    @Size(max = 500, message = "变更原因长度不能超过500")
    private String changeReason;

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }

    public Long getBeforeDeptId() { return beforeDeptId; }
    public void setBeforeDeptId(Long beforeDeptId) { this.beforeDeptId = beforeDeptId; }

    public Long getAfterDeptId() { return afterDeptId; }
    public void setAfterDeptId(Long afterDeptId) { this.afterDeptId = afterDeptId; }

    public Long getAfterCustodianId() { return afterCustodianId; }
    public void setAfterCustodianId(Long afterCustodianId) { this.afterCustodianId = afterCustodianId; }

    public Long getAfterSiteId() { return afterSiteId; }
    public void setAfterSiteId(Long afterSiteId) { this.afterSiteId = afterSiteId; }

    public String getAfterStatus() { return afterStatus; }
    public void setAfterStatus(String afterStatus) { this.afterStatus = afterStatus; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
